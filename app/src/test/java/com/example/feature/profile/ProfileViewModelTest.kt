package com.example.feature.profile

import com.example.domain.model.AccountStatus
import com.example.domain.model.ContactMethod
import com.example.domain.model.PrivateContact
import com.example.domain.model.UserProfile
import com.example.domain.repository.AuthRepository
import com.example.domain.repository.AuthSessionState
import com.example.domain.repository.AuthUser
import com.example.domain.repository.ProfileRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ProfileViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `loads public profile and private contact independently`() = runTest {
        val fakeAuth = FakeAuthRepository(AuthUser(uid = "uid_1", displayName = "Sita", photoUrl = null))
        val fakeProfileRepo = FakeProfileRepository()
        val viewModel = ProfileViewModel(fakeAuth, fakeProfileRepo)

        val collectJob = launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.uiState.collect()
        }
        advanceUntilIdle()

        val state = viewModel.uiState.value
        assertTrue(state is ProfileUiState.Loaded)
        val loaded = state as ProfileUiState.Loaded
        assertEquals("Sita", loaded.profile.displayName)
        assertEquals(null, loaded.privateContact)

        collectJob.cancel()
    }

    @Test
    fun `rejects invalid display name before calling repository`() = runTest {
        val fakeAuth = FakeAuthRepository(AuthUser(uid = "uid_1", displayName = "Sita", photoUrl = null))
        val fakeProfileRepo = FakeProfileRepository()
        val viewModel = ProfileViewModel(fakeAuth, fakeProfileRepo)
        advanceUntilIdle()

        viewModel.savePublicProfile(displayName = "A", areaLabel = "Hetauda Ward 4")
        advanceUntilIdle()

        assertTrue(viewModel.formState.value.displayNameError)
        assertEquals(0, fakeProfileRepo.updatePublicProfileCalls)
    }

    @Test
    fun `normalizes Nepal phone number and saves private contact`() = runTest {
        val fakeAuth = FakeAuthRepository(AuthUser(uid = "uid_1", displayName = "Sita", photoUrl = null))
        val fakeProfileRepo = FakeProfileRepository()
        val viewModel = ProfileViewModel(fakeAuth, fakeProfileRepo)
        advanceUntilIdle()

        viewModel.savePrivateContact(rawPhone = "9841234567", preferredMethod = ContactMethod.WHATSAPP)
        advanceUntilIdle()

        assertFalse(viewModel.formState.value.phoneError)
        assertEquals("+9779841234567", fakeProfileRepo.privateContactFlow.value?.phoneE164)
        assertEquals(ContactMethod.WHATSAPP, fakeProfileRepo.privateContactFlow.value?.preferredMethod)
    }

    @Test
    fun `rejects invalid phone number without saving`() = runTest {
        val fakeAuth = FakeAuthRepository(AuthUser(uid = "uid_1", displayName = "Sita", photoUrl = null))
        val fakeProfileRepo = FakeProfileRepository()
        val viewModel = ProfileViewModel(fakeAuth, fakeProfileRepo)
        advanceUntilIdle()

        viewModel.savePrivateContact(rawPhone = "invalid-phone", preferredMethod = ContactMethod.SMS)
        advanceUntilIdle()

        assertTrue(viewModel.formState.value.phoneError)
        assertEquals(null, fakeProfileRepo.privateContactFlow.value)
    }

    private class FakeAuthRepository(
        override val currentUser: AuthUser?,
    ) : AuthRepository {
        override val authState: Flow<AuthSessionState> = MutableStateFlow(
            currentUser?.let { AuthSessionState.Authenticated(it) } ?: AuthSessionState.Unauthenticated
        )

        override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> =
            Result.success(requireNotNull(currentUser))

        override suspend fun signOut() = Unit
    }

    private class FakeProfileRepository : ProfileRepository {
        val publicProfileFlow = MutableStateFlow<UserProfile?>(null)
        val privateContactFlow = MutableStateFlow<PrivateContact?>(null)
        var updatePublicProfileCalls: Int = 0

        override suspend fun ensureUserProfileExists(
            uid: String,
            defaultDisplayName: String,
            defaultPhotoUrl: String?,
        ): Result<UserProfile> {
            val profile = UserProfile(
                uid = uid,
                displayName = defaultDisplayName.ifBlank { "UPAHAR Neighbor" },
                photoUrl = defaultPhotoUrl,
                areaLabel = "",
                givenCount = 0,
                receivedCount = 0,
                status = AccountStatus.ACTIVE,
                createdAtEpochMillis = 1_700_000_000_000L,
                updatedAtEpochMillis = 1_700_000_000_000L,
            )
            publicProfileFlow.value = profile
            return Result.success(profile)
        }

        override fun observePublicProfile(uid: String): Flow<UserProfile?> = publicProfileFlow

        override suspend fun updatePublicProfile(
            uid: String,
            displayName: String,
            areaLabel: String,
        ): Result<Unit> {
            updatePublicProfileCalls++
            publicProfileFlow.value = publicProfileFlow.value?.copy(
                displayName = displayName,
                areaLabel = areaLabel,
            )
            return Result.success(Unit)
        }

        override fun observePrivateContact(uid: String): Flow<PrivateContact?> = privateContactFlow

        override suspend fun savePrivateContact(
            uid: String,
            phoneE164: String,
            preferredMethod: ContactMethod,
        ): Result<Unit> {
            privateContactFlow.value = PrivateContact(
                uid = uid,
                phoneE164 = phoneE164,
                preferredMethod = preferredMethod,
                updatedAtEpochMillis = 1_700_000_000_000L,
            )
            return Result.success(Unit)
        }

        override suspend fun removePrivateContact(uid: String): Result<Unit> {
            privateContactFlow.value = null
            return Result.success(Unit)
        }
    }
}
