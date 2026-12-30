package com.example.feature.auth

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.UpaharStatusBarAppearance
import com.example.ui.theme.BrandGreen
import com.example.ui.theme.BrandGreenDark
import com.example.ui.theme.CardShadow
import com.example.ui.theme.CardShadowAmbient
import com.example.ui.theme.SurfaceWhite
import com.example.ui.theme.UpaharDimens

@Composable
fun SplashScreen(
    modifier: Modifier = Modifier,
) {
    UpaharStatusBarAppearance(lightIcons = true)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .fillMaxSize()
            .background(
                brush = Brush.verticalGradient(
                    colors = listOf(BrandGreen, BrandGreenDark),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(UpaharDimens.Space32),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Surface(
                shape = CircleShape,
                color = SurfaceWhite,
                tonalElevation = UpaharDimens.CardTonalElevation,
                modifier = Modifier
                    .size(184.dp)
                    .shadow(
                        elevation = 12.dp,
                        shape = CircleShape,
                        ambientColor = CardShadowAmbient,
                        spotColor = CardShadow,
                    ),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(UpaharDimens.Space20),
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.upahar_official_logo),
                        contentDescription = stringResource(R.string.brand_logo_content_description),
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }

            Spacer(modifier = Modifier.height(UpaharDimens.Space24))

            Text(
                text = stringResource(R.string.splash_tagline),
                style = MaterialTheme.typography.titleMedium,
                color = SurfaceWhite.copy(alpha = 0.94f),
                textAlign = TextAlign.Center,
            )

            Spacer(modifier = Modifier.height(UpaharDimens.Space32))

            CircularProgressIndicator(
                color = SurfaceWhite,
                trackColor = SurfaceWhite.copy(alpha = 0.24f),
                strokeWidth = 3.dp,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}
