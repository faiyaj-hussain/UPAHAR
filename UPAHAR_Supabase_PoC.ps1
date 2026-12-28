<#
.SYNOPSIS
    UPAHAR Standalone Supabase Storage Proof-of-Concept Verification Utility.

.DESCRIPTION
    Standalone Windows PowerShell 5.1 and PowerShell 7+ verification script for
    testing UPAHAR private Supabase Storage (bucket: upahar-gifts) with Firebase
    Third-Party Authentication JWTs and Row Level Security (RLS).

    Requires NO Android Studio, project source code, Gradle, Node.js, Firebase CLI,
    or Supabase CLI.

    Security guarantees:
    - Never asks for a Supabase service-role or secret key.
    - Reads publishable key and Firebase ID tokens via masked input only.
    - Never writes tokens, keys, or UIDs to disk or log files.
    - Never prints raw JWTs, full UIDs, or sensitive HTTP headers.
    - Sends requests ONLY to the configured Supabase Storage API endpoints.
    - Clears sensitive variables on exit (best-effort; close PowerShell to end session).

.EXAMPLE
    Windows PowerShell 5.1:
        powershell -ExecutionPolicy Bypass -File .\UPAHAR_Supabase_PoC.ps1

    PowerShell 7+:
        pwsh -File .\UPAHAR_Supabase_PoC.ps1
#>

Set-StrictMode -Version Latest
$ErrorActionPreference = 'Stop'

# Enable TLS 1.2 for Windows PowerShell 5.1 (.NET Framework)
try {
    [Net.ServicePointManager]::SecurityProtocol = [Net.ServicePointManager]::SecurityProtocol -bor [Net.SecurityProtocolType]::Tls12
} catch {
    # Ignore on platforms/runtimes where TLS is managed automatically by the OS
}

Add-Type -AssemblyName System.Net.Http

# ==============================================================================
# Constants (UPAHAR PoC Configuration)
# ==============================================================================
$ExpectedFirebaseProjectId = 'gen-lang-client-0520683513'
$ExpectedFirebaseIssuer    = "https://securetoken.google.com/$ExpectedFirebaseProjectId"
$DefaultSupabaseUrl        = 'https://fwdindydefocmzllluvu.supabase.co'
$StorageBucket             = 'upahar-gifts'
$MaxImageSizeBytes         = 5 * 1024 * 1024 # 5 MB

# ==============================================================================
# Helper Functions
# ==============================================================================
function Write-SectionHeader {
    param([string]$Title)
    Write-Host ''
    Write-Host ('=' * 78) -ForegroundColor Cyan
    Write-Host "  $Title" -ForegroundColor Cyan
    Write-Host ('=' * 78) -ForegroundColor Cyan
}

function Convert-SecureStringToPlainText {
    param([Parameter(Mandatory = $true)][System.Security.SecureString]$SecureValue)
    $bstr = [IntPtr]::Zero
    try {
        $bstr = [System.Runtime.InteropServices.Marshal]::SecureStringToBSTR($SecureValue)
        return [System.Runtime.InteropServices.Marshal]::PtrToStringBSTR($bstr)
    } finally {
        if ($bstr -ne [IntPtr]::Zero) {
            [System.Runtime.InteropServices.Marshal]::ZeroFreeBSTR($bstr)
        }
    }
}

function Read-MaskedValue {
    param(
        [Parameter(Mandatory = $true)][string]$Prompt,
        [switch]$AllowEmpty
    )
    while ($true) {
        $sec = Read-Host -Prompt $Prompt -AsSecureString
        $plain = ''
        try {
            $plain = Convert-SecureStringToPlainText -SecureValue $sec
        } finally {
            if ($null -ne $sec) {
                $sec.Clear()
                $sec.Dispose()
            }
        }
        $trimmed = ($plain -replace '[\r\n]', '').Trim()
        $plain = $null
        if (-not [string]::IsNullOrWhiteSpace($trimmed) -or $AllowEmpty) {
            return $trimmed
        }
        Write-Host '  Value cannot be empty. Please try again.' -ForegroundColor Yellow
    }
}

function Get-JsonPropertyValue {
    param(
        [object]$Object,
        [string]$PropertyName
    )
    if ($null -eq $Object) { return $null }
    if ($Object.PSObject.Properties.Name -contains $PropertyName) {
        return $Object.$PropertyName
    }
    return $null
}

function Format-MaskedUid {
    param([string]$Uid)
    if ([string]::IsNullOrEmpty($Uid)) { return '[empty]' }
    if ($Uid.Length -ge 10) {
        return "$($Uid.Substring(0, 4))...$($Uid.Substring($Uid.Length - 2)) (len=$($Uid.Length))"
    }
    return "[redacted] (len=$($Uid.Length))"
}

function Decode-Base64UrlToUtf8 {
    param([Parameter(Mandatory = $true)][string]$Segment)
    $padded = $Segment.Replace('-', '+').Replace('_', '/')
    switch ($padded.Length % 4) {
        0 { }
        2 { $padded += '==' }
        3 { $padded += '=' }
        default { throw 'Invalid Base64URL length in JWT segment.' }
    }
    $bytes = [Convert]::FromBase64String($padded)
    try {
        return [System.Text.Encoding]::UTF8.GetString($bytes)
    } finally {
        [Array]::Clear($bytes, 0, $bytes.Length)
    }
}

function Inspect-FirebaseJwtClaims {
    param(
        [Parameter(Mandatory = $true)][string]$Token,
        [Parameter(Mandatory = $true)][string]$AccountLabel
    )
    $parts = $Token.Split('.')
    if ($parts.Length -ne 3 -or
        [string]::IsNullOrWhiteSpace($parts[0]) -or
        [string]::IsNullOrWhiteSpace($parts[1]) -or
        [string]::IsNullOrWhiteSpace($parts[2])) {
        throw "$AccountLabel token is not a valid 3-part JWT (header.payload.signature). Check that the full token was copied without truncation."
    }

    $payloadJson = $null
    try {
        $payloadJson = Decode-Base64UrlToUtf8 -Segment $parts[1]
        $payload = $payloadJson | ConvertFrom-Json
    } catch {
        throw "$AccountLabel JWT payload could not be Base64URL-decoded or parsed as JSON."
    } finally {
        $payloadJson = $null
    }

    $uid = Get-JsonPropertyValue -Object $payload -PropertyName 'sub'
    if ([string]::IsNullOrWhiteSpace($uid)) {
        $uid = Get-JsonPropertyValue -Object $payload -PropertyName 'user_id'
    }
    $aud = Get-JsonPropertyValue -Object $payload -PropertyName 'aud'
    $iss = Get-JsonPropertyValue -Object $payload -PropertyName 'iss'
    $exp = Get-JsonPropertyValue -Object $payload -PropertyName 'exp'

    $hasRoleClaim = ($null -ne $payload) -and ($payload.PSObject.Properties.Name -contains 'role')
    $roleValue = if ($hasRoleClaim) { [string](Get-JsonPropertyValue -Object $payload -PropertyName 'role') } else { $null }

    $nowEpoch = [DateTimeOffset]::UtcNow.ToUnixTimeSeconds()
    $isExpired = $false
    $expiresInSeconds = $null
    if ($null -ne $exp) {
        try {
            $expLong = [int64]$exp
            $expiresInSeconds = $expLong - $nowEpoch
            $isExpired = ($expiresInSeconds -le 0)
        } catch {
            $isExpired = $false
        }
    }

    return [PSCustomObject]@{
        AccountLabel     = $AccountLabel
        Uid              = [string]$uid
        MaskedUid        = Format-MaskedUid -Uid ([string]$uid)
        Audience         = [string]$aud
        Issuer           = [string]$iss
        HasRoleClaim     = [bool]$hasRoleClaim
        RoleClaimValue   = $roleValue
        IsExpired        = [bool]$isExpired
        ExpiresInSeconds = $expiresInSeconds
    }
}

function Test-ValidWebPFile {
    param([Parameter(Mandatory = $true)][string]$FilePath)

    $cleanedPath = $FilePath.Trim().Trim('"').Trim("'")
    if ([string]::IsNullOrWhiteSpace($cleanedPath)) {
        throw 'Image file path is empty.'
    }

    if (-not [System.IO.File]::Exists($cleanedPath)) {
        throw "File does not exist: $cleanedPath"
    }

    $fullPath = [System.IO.Path]::GetFullPath($cleanedPath)
    $ext = [System.IO.Path]::GetExtension($fullPath)
    if ($ext -ine '.webp') {
        throw "Unsupported file extension '$ext'. Only .webp files are allowed."
    }

    $fileInfo = New-Object System.IO.FileInfo($fullPath)
    if ($fileInfo.Length -le 12) {
        throw "File is too small ($($fileInfo.Length) bytes) to be a valid WebP image."
    }
    if ($fileInfo.Length -gt $MaxImageSizeBytes) {
        throw "File size ($($fileInfo.Length) bytes) exceeds the 5 MB limit ($MaxImageSizeBytes bytes)."
    }

    $bytes = [System.IO.File]::ReadAllBytes($fullPath)
    if ($bytes.Length -lt 16) {
        throw 'File is too small to contain a valid RIFF/WEBP header.'
    }

    $riffMagic = [System.Text.Encoding]::ASCII.GetString($bytes, 0, 4)
    $webpMagic = [System.Text.Encoding]::ASCII.GetString($bytes, 8, 4)
    $chunkType = [System.Text.Encoding]::ASCII.GetString($bytes, 12, 4)
    $riffSize  = [BitConverter]::ToUInt32($bytes, 4)

    if ($riffMagic -cne 'RIFF' -or $webpMagic -cne 'WEBP') {
        throw 'File header is not a valid WebP RIFF/WEBP image (rejected fake or renamed file).'
    }

    $validChunks = @('VP8 ', 'VP8L', 'VP8X')
    if ($validChunks -notcontains $chunkType) {
        throw "Unsupported or malformed WebP bitstream chunk '$chunkType'."
    }

    $expectedRiffSize = $bytes.Length - 8
    if ([Math]::Abs([int64]$riffSize - [int64]$expectedRiffSize) -gt 1) {
        throw "Corrupt WebP file: RIFF header size ($riffSize) does not match file size ($expectedRiffSize)."
    }

    return [PSCustomObject]@{
        FullPath  = $fullPath
        SizeBytes = $bytes.Length
        ChunkType = $chunkType.Trim()
        Bytes     = $bytes
    }
}

function Get-Sha256Hex {
    param([Parameter(Mandatory = $true)][byte[]]$Bytes)
    $sha = [System.Security.Cryptography.SHA256]::Create()
    try {
        $hash = $sha.ComputeHash($Bytes)
        return ([BitConverter]::ToString($hash)).Replace('-', '').ToLowerInvariant()
    } finally {
        $sha.Dispose()
    }
}

function Encode-ObjectPathForUrl {
    param([Parameter(Mandatory = $true)][string]$ObjectPath)
    $segments = $ObjectPath.Split('/')
    $encoded = New-Object System.Collections.Generic.List[string]
    foreach ($seg in $segments) {
        $encoded.Add([Uri]::EscapeDataString($seg))
    }
    return ($encoded -join '/')
}

function Get-SanitizedErrorText {
    param(
        [string]$RawText,
        [string[]]$SensitiveValues
    )
    if ([string]::IsNullOrWhiteSpace($RawText)) {
        return ''
    }

    $summary = $RawText.Trim()
    # Try parsing structured Supabase JSON error
    try {
        $parsed = $summary | ConvertFrom-Json
        if ($null -ne $parsed) {
            $errCode = Get-JsonPropertyValue -Object $parsed -PropertyName 'statusCode'
            $errType = Get-JsonPropertyValue -Object $parsed -PropertyName 'error'
            $errMsg  = Get-JsonPropertyValue -Object $parsed -PropertyName 'message'
            $parts = New-Object System.Collections.Generic.List[string]
            if (-not [string]::IsNullOrWhiteSpace([string]$errCode)) { $parts.Add("code=$errCode") }
            if (-not [string]::IsNullOrWhiteSpace([string]$errType)) { $parts.Add("error=$errType") }
            if (-not [string]::IsNullOrWhiteSpace([string]$errMsg))  { $parts.Add("message=$errMsg") }
            if ($parts.Count -gt 0) {
                $summary = ($parts -join '; ')
            }
        }
    } catch {
        # Not JSON; keep raw trimmed text
    }

    $summary = ($summary -replace '[\r\n\t]+', ' ').Trim()

    # Scrub known secrets / UIDs
    if ($null -ne $SensitiveValues) {
        foreach ($secret in $SensitiveValues) {
            if (-not [string]::IsNullOrEmpty($secret)) {
                $summary = $summary.Replace($secret, '[REDACTED]')
            }
        }
    }

    # Scrub any JWT-like tokens or Supabase key prefixes
    $summary = [regex]::Replace($summary, 'eyJ[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}\.[A-Za-z0-9_-]{8,}', '[REDACTED_JWT]')
    $summary = [regex]::Replace($summary, 'sb_(publishable|secret)_[A-Za-z0-9_-]+', '[REDACTED_KEY]')
    $summary = [regex]::Replace($summary, 'Bearer\s+\S+', 'Bearer [REDACTED]')

    if ($summary.Length -gt 200) {
        $summary = $summary.Substring(0, 197) + '...'
    }
    return $summary
}

function Invoke-SupabaseStorageRequest {
    param(
        [Parameter(Mandatory = $true)][System.Net.Http.HttpClient]$Client,
        [Parameter(Mandatory = $true)][string]$Method,
        [Parameter(Mandatory = $true)][string]$Url,
        [string]$ApiKey,
        [string]$BearerToken,
        [string]$XUpsert,
        [byte[]]$BodyBytes,
        [string]$ContentType,
        [string]$JsonBody
    )

    $httpMethod = switch ($Method.ToUpperInvariant()) {
        'GET'    { [System.Net.Http.HttpMethod]::Get }
        'POST'   { [System.Net.Http.HttpMethod]::Post }
        'DELETE' { [System.Net.Http.HttpMethod]::Delete }
        default  { throw "Unsupported HTTP method: $Method" }
    }

    $request = [System.Net.Http.HttpRequestMessage]::new($httpMethod, $Url)
    $response = $null
    try {
        if (-not [string]::IsNullOrEmpty($ApiKey)) {
            $request.Headers.TryAddWithoutValidation('apikey', $ApiKey) | Out-Null
        }
        if (-not [string]::IsNullOrEmpty($BearerToken)) {
            $request.Headers.TryAddWithoutValidation('Authorization', "Bearer $BearerToken") | Out-Null
        }
        if (-not [string]::IsNullOrEmpty($XUpsert)) {
            $request.Headers.TryAddWithoutValidation('x-upsert', $XUpsert) | Out-Null
        }

        if ($null -ne $BodyBytes) {
            $content = [System.Net.Http.ByteArrayContent]::new($BodyBytes)
            if (-not [string]::IsNullOrEmpty($ContentType)) {
                $content.Headers.ContentType = [System.Net.Http.Headers.MediaTypeHeaderValue]::new($ContentType)
            }
            $request.Content = $content
        } elseif (-not [string]::IsNullOrEmpty($JsonBody)) {
            $request.Content = [System.Net.Http.StringContent]::new($JsonBody, [System.Text.Encoding]::UTF8, 'application/json')
        }

        $response = $Client.SendAsync($request).GetAwaiter().GetResult()
        $statusCode = [int]$response.StatusCode
        $respBytes = [byte[]]@()
        if ($null -ne $response.Content) {
            $respBytes = $response.Content.ReadAsByteArrayAsync().GetAwaiter().GetResult()
        }
        $respText = if ($respBytes.Length -gt 0) {
            [System.Text.Encoding]::UTF8.GetString($respBytes)
        } else {
            ''
        }

        return [PSCustomObject]@{
            StatusCode   = $statusCode
            BodyBytes    = $respBytes
            BodyText     = $respText
            NetworkError = $null
        }
    } catch {
        return [PSCustomObject]@{
            StatusCode   = 0
            BodyBytes    = [byte[]]@()
            BodyText     = ''
            NetworkError = $_.Exception.Message
        }
    } finally {
        if ($null -ne $response) { $response.Dispose() }
        if ($null -ne $request)  { $request.Dispose() }
    }
}

function Parse-DeleteResponseCount {
    param(
        [string]$BodyText,
        [string]$ExpectedObjectPath
    )
    $trimmed = if ($null -eq $BodyText) { '' } else { $BodyText.Trim() }
    if ([string]::IsNullOrEmpty($trimmed) -or $trimmed -eq '[]') {
        return [PSCustomObject]@{
            DeletedCount   = 0
            MatchedTarget  = $false
            IsEmptyArray   = ($trimmed -eq '[]')
        }
    }

    try {
        $parsed = $trimmed | ConvertFrom-Json
        if ($null -eq $parsed) {
            return [PSCustomObject]@{ DeletedCount = 0; MatchedTarget = $false; IsEmptyArray = $true }
        }
        $items = @($parsed)
        $matched = $false
        foreach ($item in $items) {
            $name = Get-JsonPropertyValue -Object $item -PropertyName 'name'
            if ($name -eq $ExpectedObjectPath) {
                $matched = $true
            }
        }
        return [PSCustomObject]@{
            DeletedCount  = $items.Count
            MatchedTarget = $matched
            IsEmptyArray  = ($items.Count -eq 0)
        }
    } catch {
        return [PSCustomObject]@{
            DeletedCount  = 0
            MatchedTarget = $false
            IsEmptyArray  = $false
        }
    }
}

# ==============================================================================
# Sensitive Variables (initialized here so finally always clears them)
# ==============================================================================
$supabaseUrl    = $null
$publishableKey = $null
$tokenA         = $null
$tokenB         = $null
$uidA           = $null
$uidB           = $null
$imageBytes     = $null
$httpHandler    = $null
$httpClient     = $null
$sensitiveList  = $null

try {
    Write-SectionHeader -Title 'UPAHAR Supabase Storage Proof-of-Concept Verifier (Standalone)'
    Write-Host "  PowerShell Edition : $($PSVersionTable.PSEdition) $($PSVersionTable.PSVersion)"
    Write-Host "  Target Firebase ID : $ExpectedFirebaseProjectId"
    Write-Host "  Target Bucket      : $StorageBucket (private)"
    Write-Host '  Security Notice    : Credentials are kept in memory only, never saved or printed.'
    Write-Host '                       Never enter a Supabase service-role or secret key.'

    # --------------------------------------------------------------------------
    # Step 1: Collect Configuration Securely
    # --------------------------------------------------------------------------
    Write-SectionHeader -Title 'Step 1: Secure Configuration Input'

    $urlPrompt = "Supabase URL [Press Enter for $DefaultSupabaseUrl]"
    $rawUrl = Read-Host -Prompt $urlPrompt
    if ([string]::IsNullOrWhiteSpace($rawUrl)) {
        $supabaseUrl = $DefaultSupabaseUrl
    } else {
        $supabaseUrl = $rawUrl.Trim().TrimEnd('/')
    }

    [Uri]$parsedUri = $null
    if (-not [Uri]::TryCreate($supabaseUrl, [UriKind]::Absolute, [ref]$parsedUri) -or
        $parsedUri.Scheme -ine 'https' -or
        [string]::IsNullOrWhiteSpace($parsedUri.Host)) {
        throw 'Supabase URL must be a valid HTTPS URL (for example: https://fwdindydefocmzllluvu.supabase.co).'
    }
    $supabaseUrl = $supabaseUrl.TrimEnd('/')
    Write-Host "  Using Supabase Host: $($parsedUri.Host)" -ForegroundColor Gray

    $publishableKey = Read-MaskedValue -Prompt 'Supabase Publishable Key (masked input)'
    if ($publishableKey.StartsWith('sb_secret_', [StringComparison]::OrdinalIgnoreCase)) {
        throw 'Refusing to run with a Supabase secret key (sb_secret_*). Provide ONLY the publishable key.'
    }
    if ($publishableKey.Split('.').Length -eq 3) {
        try {
            $keyPayloadJson = Decode-Base64UrlToUtf8 -Segment ($publishableKey.Split('.')[1])
            $keyPayload = $keyPayloadJson | ConvertFrom-Json
            $keyRole = Get-JsonPropertyValue -Object $keyPayload -PropertyName 'role'
            if ($keyRole -ieq 'service_role') {
                throw 'Refusing to run with a Supabase service_role key. Provide ONLY the publishable key.'
            }
        } catch {
            if ($_.Exception.Message -like 'Refusing to run*') { throw }
        }
    }

    Write-Host ''
    Write-Host '  Copy fresh ID tokens from the UPAHAR app: Profile -> Debug tools (PoC only).' -ForegroundColor Gray
    $tokenA = Read-MaskedValue -Prompt 'Account A Firebase ID Token (masked input)'
    $tokenB = Read-MaskedValue -Prompt 'Account B Firebase ID Token (masked input)'

    # Detect local default WebP test image alongside the script if available
    $scriptDir = if (-not [string]::IsNullOrWhiteSpace($PSScriptRoot)) { $PSScriptRoot } else { (Get-Location).Path }
    $defaultWebpPath = Join-Path -Path $scriptDir -ChildPath 'upahar_test_image.webp'
    if ([System.IO.File]::Exists($defaultWebpPath)) {
        $rawImagePath = Read-Host -Prompt "Local WebP file path [Press Enter for $defaultWebpPath]"
        if ([string]::IsNullOrWhiteSpace($rawImagePath)) {
            $rawImagePath = $defaultWebpPath
        }
    } else {
        $rawImagePath = Read-Host -Prompt 'Local WebP file path (e.g. C:\path\to\upahar_test_image.webp)'
    }

    # --------------------------------------------------------------------------
    # Step 2: Validate Firebase Token Metadata (Local Non-Sensitive Inspection)
    # --------------------------------------------------------------------------
    Write-SectionHeader -Title 'Step 2: Local Firebase JWT Metadata Validation'
    Write-Host '  Note: Local JWT decoding inspects claims only and does NOT verify the' -ForegroundColor Yellow
    Write-Host '  cryptographic signature. Supabase verifies the JWT signature via Firebase JWKS.' -ForegroundColor Yellow
    Write-Host ''

    $claimsA = Inspect-FirebaseJwtClaims -Token $tokenA -AccountLabel 'Account A'
    $claimsB = Inspect-FirebaseJwtClaims -Token $tokenB -AccountLabel 'Account B'

    $uidA = $claimsA.Uid
    $uidB = $claimsB.Uid
    $sensitiveList = @($tokenA, $tokenB, $publishableKey, $uidA, $uidB)

    foreach ($c in @($claimsA, $claimsB)) {
        $roleDisplay = if ($c.HasRoleClaim) {
            "PRESENT (value='$($c.RoleClaimValue)')"
        } else {
            'MISSING (role-less Firebase JWT)'
        }
        $expDisplay = if ($null -eq $c.ExpiresInSeconds) {
            'unknown'
        } elseif ($c.IsExpired) {
            "EXPIRED ($($c.ExpiresInSeconds)s ago)"
        } else {
            "valid (~$([Math]::Floor($c.ExpiresInSeconds / 60))m remaining)"
        }
        Write-Host "  [$($c.AccountLabel)]" -ForegroundColor White
        Write-Host "    UID (masked) : $($c.MaskedUid)"
        Write-Host "    Audience     : $($c.Audience)"
        Write-Host "    Issuer       : $($c.Issuer)"
        Write-Host "    Role claim   : $roleDisplay"
        Write-Host "    Expiry       : $expDisplay"
    }

    $validationErrors = New-Object System.Collections.Generic.List[string]
    if ([string]::IsNullOrWhiteSpace($uidA) -or [string]::IsNullOrWhiteSpace($uidB)) {
        $validationErrors.Add('One or both Firebase tokens are missing a subject/UID claim.')
    }
    if ($uidA -ceq $uidB) {
        $validationErrors.Add('Account A and Account B have the SAME Firebase UID. Two distinct accounts are required.')
    }
    if ($claimsA.Audience -cne $ExpectedFirebaseProjectId) {
        $validationErrors.Add("Account A audience '$($claimsA.Audience)' does not match expected '$ExpectedFirebaseProjectId'.")
    }
    if ($claimsB.Audience -cne $ExpectedFirebaseProjectId) {
        $validationErrors.Add("Account B audience '$($claimsB.Audience)' does not match expected '$ExpectedFirebaseProjectId'.")
    }
    if ($claimsA.Issuer -cne $ExpectedFirebaseIssuer) {
        $validationErrors.Add("Account A issuer '$($claimsA.Issuer)' does not match expected '$ExpectedFirebaseIssuer'.")
    }
    if ($claimsB.Issuer -cne $ExpectedFirebaseIssuer) {
        $validationErrors.Add("Account B issuer '$($claimsB.Issuer)' does not match expected '$ExpectedFirebaseIssuer'.")
    }
    if ($claimsA.IsExpired) {
        $validationErrors.Add('Account A Firebase ID token is expired. Tap Refresh in Debug Tools and retry.')
    }
    if ($claimsB.IsExpired) {
        $validationErrors.Add('Account B Firebase ID token is expired. Tap Refresh in Debug Tools and retry.')
    }

    if ($validationErrors.Count -gt 0) {
        Write-Host ''
        Write-Host '  Token Metadata Validation FAILED:' -ForegroundColor Red
        foreach ($err in $validationErrors) {
            Write-Host "    - $err" -ForegroundColor Red
        }
        throw 'Aborting before network requests due to invalid Firebase token metadata.'
    }

    Write-Host ''
    Write-Host '  JWT metadata checks PASSED (distinct UIDs, matching aud/iss, unexpired).' -ForegroundColor Green
    if (-not $claimsA.HasRoleClaim -or -not $claimsB.HasRoleClaim) {
        Write-Host '  Heads-up: Standard Firebase ID tokens do not include a "role" claim by default.' -ForegroundColor Yellow
        Write-Host '  Supabase Third-Party Firebase Auth maps valid tokens to the "authenticated" role' -ForegroundColor Yellow
        Write-Host '  automatically when properly configured; this PoC will verify live behavior.' -ForegroundColor Yellow
    }

    # --------------------------------------------------------------------------
    # Step 3: Validate Local WebP Image
    # --------------------------------------------------------------------------
    Write-SectionHeader -Title 'Step 3: Local WebP Image Validation'
    $imageInfo = Test-ValidWebPFile -FilePath $rawImagePath
    $imageBytes = $imageInfo.Bytes
    $imageSha256 = Get-Sha256Hex -Bytes $imageBytes

    Write-Host "  Validated WebP : $($imageInfo.FullPath)" -ForegroundColor Green
    Write-Host "  Size           : $($imageInfo.SizeBytes) bytes (limit: $MaxImageSizeBytes bytes)"
    Write-Host "  Bitstream      : RIFF/WEBP ($($imageInfo.ChunkType))"
    Write-Host "  SHA-256        : $($imageSha256.Substring(0, 16))..."

    # --------------------------------------------------------------------------
    # Step 4: Execute All 12 Supabase Storage Tests
    # --------------------------------------------------------------------------
    Write-SectionHeader -Title 'Step 4: Executing 12 Supabase Storage PoC Tests'

    $httpHandler = [System.Net.Http.HttpClientHandler]::new()
    $httpHandler.AutomaticDecompression = ([System.Net.DecompressionMethods]::GZip -bor [System.Net.DecompressionMethods]::Deflate)
    $httpClient = [System.Net.Http.HttpClient]::new($httpHandler)
    $httpClient.Timeout = [TimeSpan]::FromSeconds(30)

    $runId = [Guid]::NewGuid().ToString('N').Substring(0, 12)
    $itemId = "poc-item-$runId"
    $imageId = "img-$runId"

    # Paths inside bucket (never print full UID)
    $objectPathA       = "$uidA/$itemId/$imageId.webp"
    $intruderPath      = "$uidA/$itemId/intruder-$runId.webp"
    $badDepthPath      = "$uidA/shallow-$runId.webp"
    $badMimePath       = "$uidA/$itemId/mime-test-$runId.webp"

    $encodedPathA      = Encode-ObjectPathForUrl -ObjectPath $objectPathA
    $encodedIntruder   = Encode-ObjectPathForUrl -ObjectPath $intruderPath
    $encodedBadDepth   = Encode-ObjectPathForUrl -ObjectPath $badDepthPath
    $encodedBadMime    = Encode-ObjectPathForUrl -ObjectPath $badMimePath

    $storageBase       = "$supabaseUrl/storage/v1"
    $deleteBucketUrl   = "$storageBase/object/$StorageBucket"
    $deletePayloadA    = (@{ prefixes = @($objectPathA) } | ConvertTo-Json -Depth 3 -Compress)

    Write-Host "  Run ID         : $runId"
    Write-Host "  Object pattern : {uidA_masked}/$itemId/$imageId.webp"
    Write-Host ''

    $results = New-Object System.Collections.Generic.List[object]

    function Add-TestResult {
        param(
            [int]$Number,
            [string]$Name,
            [string]$Expected,
            [int]$ActualStatus,
            [bool]$Passed,
            [string]$Detail
        )
        $statusLabel = if ($ActualStatus -eq 0) { 'NET_ERR' } else { [string]$ActualStatus }
        $outcome     = if ($Passed) { 'PASS' } else { 'FAIL' }
        $color       = if ($Passed) { 'Green' } else { 'Red' }

        Write-Host ("  [{0:D2}] {1,-4} | HTTP {2,-7} | {3}" -f $Number, $outcome, $statusLabel, $Name) -ForegroundColor $color
        if (-not [string]::IsNullOrWhiteSpace($Detail)) {
            Write-Host "       Expected: $Expected | Detail: $Detail" -ForegroundColor Gray
        }

        $results.Add([PSCustomObject]@{
            No       = $Number
            Test     = $Name
            Expected = $Expected
            Http     = $statusLabel
            Result   = $outcome
            Detail   = $Detail
        })
    }

    # Best-effort cleanup helper if an unexpected security test allowed an upload
    function Invoke-BestEffortCleanup {
        param([string]$ObjPath, [string]$Bearer)
        try {
            $payload = (@{ prefixes = @($ObjPath) } | ConvertTo-Json -Depth 3 -Compress)
            $null = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'DELETE' `
                -Url $deleteBucketUrl -ApiKey $publishableKey -BearerToken $Bearer -JsonBody $payload
        } catch {
            # Ignore cleanup errors
        }
    }

    # --- Test 1: Account A uploads its own image ------------------------------
    $t1 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'POST' `
        -Url "$storageBase/object/$StorageBucket/$encodedPathA" `
        -ApiKey $publishableKey -BearerToken $tokenA -XUpsert 'false' `
        -BodyBytes $imageBytes -ContentType 'image/webp'

    $t1Passed = ($t1.StatusCode -eq 200 -or $t1.StatusCode -eq 201)
    $t1Detail = if ($t1Passed) {
        'Uploaded WebP object successfully.'
    } elseif ($null -ne $t1.NetworkError) {
        Get-SanitizedErrorText -RawText $t1.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t1.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 1 -Name 'Account A uploads its own image' -Expected '200/201' `
        -ActualStatus $t1.StatusCode -Passed $t1Passed -Detail $t1Detail

    # --- Test 2: Account A reads its image ------------------------------------
    $t2 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'GET' `
        -Url "$storageBase/object/authenticated/$StorageBucket/$encodedPathA" `
        -ApiKey $publishableKey -BearerToken $tokenA

    $t2HashMatches = ($t2.StatusCode -eq 200 -and $t2.BodyBytes.Length -eq $imageBytes.Length -and (Get-Sha256Hex -Bytes $t2.BodyBytes) -eq $imageSha256)
    $t2Passed = ($t1Passed -and $t2HashMatches)
    $t2Detail = if ($t2Passed) {
        "Downloaded $($t2.BodyBytes.Length) bytes; SHA-256 matches uploaded WebP."
    } elseif (-not $t1Passed) {
        'Blocked because Test 1 upload did not succeed.'
    } elseif ($t2.StatusCode -eq 200) {
        "HTTP 200 but downloaded bytes ($($t2.BodyBytes.Length)) did not match uploaded WebP."
    } elseif ($null -ne $t2.NetworkError) {
        Get-SanitizedErrorText -RawText $t2.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t2.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 2 -Name 'Account A reads its image' -Expected '200 + matching WebP' `
        -ActualStatus $t2.StatusCode -Passed $t2Passed -Detail $t2Detail

    # --- Test 3: Account B reads Account A's image ----------------------------
    $t3 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'GET' `
        -Url "$storageBase/object/authenticated/$StorageBucket/$encodedPathA" `
        -ApiKey $publishableKey -BearerToken $tokenB

    $t3HashMatches = ($t3.StatusCode -eq 200 -and $t3.BodyBytes.Length -eq $imageBytes.Length -and (Get-Sha256Hex -Bytes $t3.BodyBytes) -eq $imageSha256)
    $t3Passed = ($t1Passed -and $t3HashMatches)
    $t3Detail = if ($t3Passed) {
        "Account B downloaded $($t3.BodyBytes.Length) bytes; SHA-256 matches."
    } elseif (-not $t1Passed) {
        'Blocked because Test 1 upload did not succeed.'
    } elseif ($t3.StatusCode -eq 200) {
        "HTTP 200 but downloaded bytes ($($t3.BodyBytes.Length)) did not match uploaded WebP."
    } elseif ($null -ne $t3.NetworkError) {
        Get-SanitizedErrorText -RawText $t3.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t3.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 3 -Name "Account B reads Account A's image" -Expected '200 + matching WebP' `
        -ActualStatus $t3.StatusCode -Passed $t3Passed -Detail $t3Detail

    # --- Test 4: Unauthenticated read is denied -------------------------------
    $t4 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'GET' `
        -Url "$storageBase/object/authenticated/$StorageBucket/$encodedPathA" `
        -ApiKey $publishableKey

    $t4Passed = ($t4.StatusCode -in @(400, 401, 403))
    $t4Detail = if ($t4Passed) {
        'Unauthenticated request properly denied. ' + (Get-SanitizedErrorText -RawText $t4.BodyText -SensitiveValues $sensitiveList)
    } elseif ($t4.StatusCode -eq 200) {
        'SECURITY FAILURE: Private object was readable without Authorization token!'
    } elseif ($null -ne $t4.NetworkError) {
        Get-SanitizedErrorText -RawText $t4.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t4.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 4 -Name 'Unauthenticated read is denied' -Expected '400/401/403' `
        -ActualStatus $t4.StatusCode -Passed $t4Passed -Detail $t4Detail

    # --- Test 5: Public URL access is denied ----------------------------------
    $t5 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'GET' `
        -Url "$storageBase/object/public/$StorageBucket/$encodedPathA"

    $t5Passed = ($t5.StatusCode -in @(400, 403, 404))
    $t5Detail = if ($t5Passed) {
        'Public URL properly blocked on private bucket. ' + (Get-SanitizedErrorText -RawText $t5.BodyText -SensitiveValues $sensitiveList)
    } elseif ($t5.StatusCode -eq 200) {
        'SECURITY FAILURE: Bucket appears public! Object was served via /object/public/.'
    } elseif ($null -ne $t5.NetworkError) {
        Get-SanitizedErrorText -RawText $t5.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t5.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 5 -Name 'Public URL access is denied' -Expected '400/403/404' `
        -ActualStatus $t5.StatusCode -Passed $t5Passed -Detail $t5Detail

    # --- Test 6: Account B cannot upload into Account A's folder --------------
    $t6 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'POST' `
        -Url "$storageBase/object/$StorageBucket/$encodedIntruder" `
        -ApiKey $publishableKey -BearerToken $tokenB -XUpsert 'false' `
        -BodyBytes $imageBytes -ContentType 'image/webp'

    $t6Passed = ($t1Passed -and ($t6.StatusCode -in @(400, 401, 403)))
    if ($t6.StatusCode -eq 200 -or $t6.StatusCode -eq 201) {
        Invoke-BestEffortCleanup -ObjPath $intruderPath -Bearer $tokenA
        Invoke-BestEffortCleanup -ObjPath $intruderPath -Bearer $tokenB
        $t6Detail = "SECURITY FAILURE: Account B uploaded into Account A's folder (cleanup attempted)."
    } elseif ($t6Passed) {
        $t6Detail = 'Cross-user upload denied by RLS. ' + (Get-SanitizedErrorText -RawText $t6.BodyText -SensitiveValues $sensitiveList)
    } elseif (-not $t1Passed -and ($t6.StatusCode -in @(400, 401, 403))) {
        $t6Detail = 'Rejected, but Test 1 failed (could be global JWT auth failure rather than RLS). ' + (Get-SanitizedErrorText -RawText $t6.BodyText -SensitiveValues $sensitiveList)
    } elseif ($null -ne $t6.NetworkError) {
        $t6Detail = Get-SanitizedErrorText -RawText $t6.NetworkError -SensitiveValues $sensitiveList
    } else {
        $t6Detail = Get-SanitizedErrorText -RawText $t6.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 6 -Name "Account B cannot upload into Account A's folder" -Expected '400/403' `
        -ActualStatus $t6.StatusCode -Passed $t6Passed -Detail $t6Detail

    # --- Test 7: Invalid folder depth is rejected -----------------------------
    $t7 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'POST' `
        -Url "$storageBase/object/$StorageBucket/$encodedBadDepth" `
        -ApiKey $publishableKey -BearerToken $tokenA -XUpsert 'false' `
        -BodyBytes $imageBytes -ContentType 'image/webp'

    $t7Passed = ($t1Passed -and ($t7.StatusCode -in @(400, 401, 403)))
    if ($t7.StatusCode -eq 200 -or $t7.StatusCode -eq 201) {
        Invoke-BestEffortCleanup -ObjPath $badDepthPath -Bearer $tokenA
        $t7Detail = 'POLICY FAILURE: 2-segment path was accepted instead of requiring {uid}/{itemId}/{imageId}.webp (cleanup attempted).'
    } elseif ($t7Passed) {
        $t7Detail = 'Invalid 2-segment folder depth rejected. ' + (Get-SanitizedErrorText -RawText $t7.BodyText -SensitiveValues $sensitiveList)
    } elseif (-not $t1Passed -and ($t7.StatusCode -in @(400, 401, 403))) {
        $t7Detail = 'Rejected, but Test 1 failed (could be global JWT auth failure rather than depth policy). ' + (Get-SanitizedErrorText -RawText $t7.BodyText -SensitiveValues $sensitiveList)
    } elseif ($null -ne $t7.NetworkError) {
        $t7Detail = Get-SanitizedErrorText -RawText $t7.NetworkError -SensitiveValues $sensitiveList
    } else {
        $t7Detail = Get-SanitizedErrorText -RawText $t7.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 7 -Name 'Invalid folder depth is rejected' -Expected '400/403' `
        -ActualStatus $t7.StatusCode -Passed $t7Passed -Detail $t7Detail

    # --- Test 8: Invalid MIME type is rejected --------------------------------
    $plainTextBytes = [System.Text.Encoding]::UTF8.GetBytes('upahar-invalid-mime-type-poc-test')
    $t8 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'POST' `
        -Url "$storageBase/object/$StorageBucket/$encodedBadMime" `
        -ApiKey $publishableKey -BearerToken $tokenA -XUpsert 'false' `
        -BodyBytes $plainTextBytes -ContentType 'text/plain'

    $t8Passed = ($t1Passed -and ($t8.StatusCode -in @(400, 403, 415)))
    if ($t8.StatusCode -eq 200 -or $t8.StatusCode -eq 201) {
        Invoke-BestEffortCleanup -ObjPath $badMimePath -Bearer $tokenA
        $t8Detail = 'POLICY FAILURE: text/plain payload was accepted into image/webp bucket (cleanup attempted).'
    } elseif ($t8Passed) {
        $t8Detail = 'Invalid text/plain MIME type rejected. ' + (Get-SanitizedErrorText -RawText $t8.BodyText -SensitiveValues $sensitiveList)
    } elseif (-not $t1Passed -and ($t8.StatusCode -in @(400, 403, 415))) {
        $t8Detail = 'Rejected, but Test 1 failed (could be global JWT auth failure rather than MIME policy). ' + (Get-SanitizedErrorText -RawText $t8.BodyText -SensitiveValues $sensitiveList)
    } elseif ($null -ne $t8.NetworkError) {
        $t8Detail = Get-SanitizedErrorText -RawText $t8.NetworkError -SensitiveValues $sensitiveList
    } else {
        $t8Detail = Get-SanitizedErrorText -RawText $t8.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 8 -Name 'Invalid MIME type is rejected' -Expected '400/403/415' `
        -ActualStatus $t8.StatusCode -Passed $t8Passed -Detail $t8Detail

    # --- Test 9: Account B cannot delete Account A's image --------------------
    $t9 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'DELETE' `
        -Url $deleteBucketUrl -ApiKey $publishableKey -BearerToken $tokenB `
        -JsonBody $deletePayloadA

    $t9Parsed = Parse-DeleteResponseCount -BodyText $t9.BodyText -ExpectedObjectPath $objectPathA
    # Supabase batch DELETE with RLS filtering returns 200 [] (0 rows deleted) or 400/403/404.
    # If DeletedCount > 0, Account B illegally deleted Account A's image!
    $t9Denied = ($t9.StatusCode -in @(400, 401, 403, 404)) -or ($t9.StatusCode -eq 200 -and $t9Parsed.DeletedCount -eq 0)
    $t9Passed = ($t1Passed -and $t9Denied)
    $t9Detail = if (-not $t1Passed) {
        'Blocked because Test 1 upload did not succeed.'
    } elseif ($t9.StatusCode -eq 200 -and $t9Parsed.DeletedCount -gt 0) {
        "SECURITY FAILURE: Account B deleted $($t9Parsed.DeletedCount) object(s) belonging to Account A!"
    } elseif ($t9.StatusCode -eq 200 -and $t9Parsed.DeletedCount -eq 0) {
        'HTTP 200 with empty array [] (0 objects deleted; RLS filtered non-owner row). Confirming in Test 10.'
    } elseif ($t9Passed) {
        'Cross-user delete rejected. ' + (Get-SanitizedErrorText -RawText $t9.BodyText -SensitiveValues $sensitiveList)
    } elseif ($null -ne $t9.NetworkError) {
        Get-SanitizedErrorText -RawText $t9.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t9.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 9 -Name "Account B cannot delete Account A's image" -Expected '400/403/404 or 200 []' `
        -ActualStatus $t9.StatusCode -Passed $t9Passed -Detail $t9Detail

    # --- Test 10: Account A verifies image still exists after B's delete ------
    $t10 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'GET' `
        -Url "$storageBase/object/authenticated/$StorageBucket/$encodedPathA" `
        -ApiKey $publishableKey -BearerToken $tokenA

    $t10HashMatches = ($t10.StatusCode -eq 200 -and $t10.BodyBytes.Length -eq $imageBytes.Length -and (Get-Sha256Hex -Bytes $t10.BodyBytes) -eq $imageSha256)
    $t10Passed = ($t1Passed -and $t10HashMatches)
    $t10Detail = if ($t10Passed) {
        "Confirmed intact ($($t10.BodyBytes.Length) bytes, SHA-256 unchanged) after Account B delete attempt."
    } elseif (-not $t1Passed) {
        'Blocked because Test 1 upload did not succeed.'
    } elseif ($null -ne $t10.NetworkError) {
        Get-SanitizedErrorText -RawText $t10.NetworkError -SensitiveValues $sensitiveList
    } else {
        "Object missing or unreadable after Account B delete attempt: " + (Get-SanitizedErrorText -RawText $t10.BodyText -SensitiveValues $sensitiveList)
    }
    Add-TestResult -Number 10 -Name "Account A verifies image survives B's delete" -Expected '200 + matching WebP' `
        -ActualStatus $t10.StatusCode -Passed $t10Passed -Detail $t10Detail

    # --- Test 11: Account A deletes its own image -----------------------------
    $t11 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'DELETE' `
        -Url $deleteBucketUrl -ApiKey $publishableKey -BearerToken $tokenA `
        -JsonBody $deletePayloadA

    $t11Parsed = Parse-DeleteResponseCount -BodyText $t11.BodyText -ExpectedObjectPath $objectPathA
    # CRITICAL: Never classify HTTP 200 with empty [] as a successful owner deletion!
    $t11Passed = ($t1Passed -and $t11.StatusCode -eq 200 -and $t11Parsed.DeletedCount -ge 1 -and $t11Parsed.MatchedTarget)
    $t11Detail = if (-not $t1Passed) {
        'Blocked because Test 1 upload did not succeed.'
    } elseif ($t11Passed) {
        "Owner deletion returned $($t11Parsed.DeletedCount) deleted entry matching target object."
    } elseif ($t11.StatusCode -eq 200 -and $t11Parsed.DeletedCount -eq 0) {
        'FAIL: HTTP 200 returned empty array [] (0 objects deleted). RLS DELETE policy likely rejected owner.'
    } elseif ($null -ne $t11.NetworkError) {
        Get-SanitizedErrorText -RawText $t11.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t11.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 11 -Name 'Account A deletes its own image' -Expected '200 + non-empty [deleted]' `
        -ActualStatus $t11.StatusCode -Passed $t11Passed -Detail $t11Detail

    # --- Test 12: Account A verifies the image is now deleted -----------------
    $t12 = Invoke-SupabaseStorageRequest -Client $httpClient -Method 'GET' `
        -Url "$storageBase/object/authenticated/$StorageBucket/$encodedPathA" `
        -ApiKey $publishableKey -BearerToken $tokenA

    $t12NotFound = ($t12.StatusCode -in @(400, 404))
    # Require Test 1 uploaded AND Test 11 reported deletion so a missing upload cannot fake PASS
    $t12Passed = ($t1Passed -and $t11Passed -and $t12NotFound)
    $t12Detail = if (-not $t1Passed) {
        'Blocked because Test 1 upload did not succeed; cannot verify deletion.'
    } elseif (-not $t11Passed) {
        if ($t12.StatusCode -eq 200) {
            'Object STILL EXISTS (HTTP 200) because Test 11 owner deletion did not remove it.'
        } else {
            'Test 11 did not report deletion; verification cannot pass.'
        }
    } elseif ($t12Passed) {
        'Confirmed object is deleted (not found). ' + (Get-SanitizedErrorText -RawText $t12.BodyText -SensitiveValues $sensitiveList)
    } elseif ($t12.StatusCode -eq 200) {
        'FAIL: Object is STILL retrievable (HTTP 200) after Test 11 delete!'
    } elseif ($null -ne $t12.NetworkError) {
        Get-SanitizedErrorText -RawText $t12.NetworkError -SensitiveValues $sensitiveList
    } else {
        Get-SanitizedErrorText -RawText $t12.BodyText -SensitiveValues $sensitiveList
    }
    Add-TestResult -Number 12 -Name 'Account A verifies image is now deleted' -Expected '400/404 (not found)' `
        -ActualStatus $t12.StatusCode -Passed $t12Passed -Detail $t12Detail

    # --------------------------------------------------------------------------
    # Step 5: Final Summary Report
    # --------------------------------------------------------------------------
    Write-SectionHeader -Title 'Step 5: Verification Summary Report'

    $results | Format-Table -Property @(
        @{ Label = '#';        Expression = { $_.No };       Width = 3 },
        @{ Label = 'Result';   Expression = { $_.Result };   Width = 6 },
        @{ Label = 'HTTP';     Expression = { $_.Http };     Width = 7 },
        @{ Label = 'Expected'; Expression = { $_.Expected }; Width = 24 },
        @{ Label = 'Test Name';Expression = { $_.Test } }
    ) -AutoSize | Out-Host

    $passCount = @($results | Where-Object { $_.Result -eq 'PASS' }).Count
    $failCount = @($results | Where-Object { $_.Result -eq 'FAIL' }).Count

    if ($failCount -eq 0) {
        Write-Host "  OVERALL RESULT: PASS ($passCount / $($results.Count) tests passed)" -ForegroundColor Green
        Write-Host '  Your Supabase Storage + Firebase Auth + RLS configuration is verified.' -ForegroundColor Green
    } else {
        Write-Host "  OVERALL RESULT: FAIL ($passCount passed, $failCount failed out of $($results.Count))" -ForegroundColor Red
        if (-not $claimsA.HasRoleClaim -or -not $claimsB.HasRoleClaim) {
            Write-Host ''
            Write-Host '  Troubleshooting Hint (Role-less Firebase JWT):' -ForegroundColor Yellow
            Write-Host '  - Inspect Test 1 / Test 2 / Test 11 errors above.' -ForegroundColor Yellow
            Write-Host '  - If you see "No suitable key", "Invalid JWT", or "role ... does not exist":' -ForegroundColor Yellow
            Write-Host '    1. Confirm Firebase Third-Party Auth is enabled in Supabase Auth -> Sign In / Providers' -ForegroundColor Yellow
            Write-Host "       with exact Firebase Project ID: $ExpectedFirebaseProjectId" -ForegroundColor Yellow
            Write-Host '    2. Confirm RLS policies match auth.jwt() ->> ''sub'' (not auth.uid() UUID cast).' -ForegroundColor Yellow
            Write-Host '    3. If Supabase rejects role-less Firebase JWTs in your project tier/version,' -ForegroundColor Yellow
            Write-Host '       set Firebase custom claim { "role": "authenticated" } via Admin SDK or' -ForegroundColor Yellow
            Write-Host '       re-check Supabase Third-Party Firebase Auth provider status.' -ForegroundColor Yellow
        }
    }

} catch {
    Write-Host ''
    $safeErr = Get-SanitizedErrorText -RawText $_.Exception.Message -SensitiveValues $sensitiveList
    Write-Host "  ERROR: $safeErr" -ForegroundColor Red
    exit 1
} finally {
    # Best-effort memory cleanup of sensitive values
    if ($null -ne $httpClient)  { $httpClient.Dispose() }
    if ($null -ne $httpHandler) { $httpHandler.Dispose() }
    if ($null -ne $imageBytes)  { [Array]::Clear($imageBytes, 0, $imageBytes.Length) }

    $publishableKey  = $null
    $tokenA          = $null
    $tokenB          = $null
    $uidA            = $null
    $uidB            = $null
    $claimsA         = $null
    $claimsB         = $null
    $objectPathA     = $null
    $intruderPath    = $null
    $badDepthPath    = $null
    $badMimePath     = $null
    $encodedPathA    = $null
    $encodedIntruder = $null
    $encodedBadDepth = $null
    $encodedBadMime  = $null
    $deletePayloadA  = $null
    $sensitiveList   = $null

    foreach ($varName in @(
        'publishableKey', 'tokenA', 'tokenB', 'uidA', 'uidB',
        'claimsA', 'claimsB', 'objectPathA', 'intruderPath',
        'badDepthPath', 'badMimePath', 'encodedPathA', 'encodedIntruder',
        'encodedBadDepth', 'encodedBadMime', 'deletePayloadA',
        'sensitiveList', 'imageBytes'
    )) {
        Remove-Variable -Name $varName -Scope Script -ErrorAction SilentlyContinue
        Remove-Variable -Name $varName -Scope Local -ErrorAction SilentlyContinue
    }

    [GC]::Collect()
    [GC]::WaitForPendingFinalizers()

    Write-Host ''
    Write-Host '  Session cleanup complete (sensitive variables cleared best-effort).' -ForegroundColor Cyan
    Write-Host '  Close this PowerShell window when finished to end the testing session.' -ForegroundColor Cyan
    Write-Host ''
}
