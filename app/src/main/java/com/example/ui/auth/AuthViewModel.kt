package com.example.ui.auth

import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val TAG = "AuthViewModel"

enum class StorageLocation {
    LOCAL,
    FIREBASE
}

sealed interface AuthUiState {
    object Idle : AuthUiState
    object Loading : AuthUiState
    data class Success(val user: FirebaseUser) : AuthUiState
    data class Error(val message: String) : AuthUiState
}

class AuthViewModel : ViewModel() {
    private val auth: FirebaseAuth? = try {
        Firebase.auth
    } catch (t: Throwable) {
        Log.e(TAG, "Failed to initialize FirebaseAuth", t)
        null
    }

    private val _uiState = MutableStateFlow<AuthUiState>(AuthUiState.Idle)
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    private val _currentUser = MutableStateFlow<FirebaseUser?>(
        try {
            auth?.currentUser
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to read currentUser", t)
            null
        }
    )
    val currentUser: StateFlow<FirebaseUser?> = _currentUser.asStateFlow()

    private val _storageLocation = MutableStateFlow<StorageLocation?>(null)
    val storageLocation: StateFlow<StorageLocation?> = _storageLocation.asStateFlow()

    private val _previousStorageLocation = MutableStateFlow<StorageLocation?>(null)
    val previousStorageLocation: StateFlow<StorageLocation?> = _previousStorageLocation.asStateFlow()

    private val _returnToSettingsOnBack = MutableStateFlow(false)
    val returnToSettingsOnBack: StateFlow<Boolean> = _returnToSettingsOnBack.asStateFlow()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = try {
            firebaseAuth.currentUser
        } catch (_: Throwable) {
            null
        }
        _currentUser.value = user
        if (user != null) {
            _uiState.value = AuthUiState.Success(user)
        } else if (_uiState.value is AuthUiState.Success) {
            _uiState.value = AuthUiState.Idle
        }
    }

    init {
        try {
            auth?.addAuthStateListener(authStateListener)
            if (_currentUser.value != null) {
                _storageLocation.value = StorageLocation.FIREBASE
            }
        } catch (t: Throwable) {
            Log.e(TAG, "Failed to attach AuthStateListener", t)
        }
    }

    fun chooseStorageLocation(location: StorageLocation) {
        _storageLocation.value = location
        _previousStorageLocation.value = null
        _returnToSettingsOnBack.value = false
    }

    fun resetStorageChoice(fromSettings: Boolean = true) {
        val current = _storageLocation.value
        if (current != null) {
            _previousStorageLocation.value = current
        }
        _returnToSettingsOnBack.value = fromSettings && (current != null || _previousStorageLocation.value != null)
        _storageLocation.value = null
    }

    fun returnToPreviousStorage(): StorageLocation? {
        val prev = _previousStorageLocation.value ?: return null
        val restored = if (prev == StorageLocation.FIREBASE && _currentUser.value == null) {
            StorageLocation.LOCAL
        } else {
            prev
        }
        _storageLocation.value = restored
        _previousStorageLocation.value = null
        _returnToSettingsOnBack.value = false
        return restored
    }

    fun clearError() {
        _uiState.value = AuthUiState.Idle
    }

    fun signInWithGoogle(context: Context) {
        viewModelScope.launch {
            _uiState.value = AuthUiState.Loading
            try {
                val serverClientId = context.getString(R.string.default_web_client_id)
                val signInWithGoogleOption = GetSignInWithGoogleOption.Builder(serverClientId)
                    .build()

                val request = GetCredentialRequest.Builder()
                    .addCredentialOption(signInWithGoogleOption)
                    .build()

                val credentialManager = CredentialManager.create(context)
                val result = credentialManager.getCredential(
                    request = request,
                    context = context
                )

                val credential = result.credential
                if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val firebaseAuth = auth
                    if (firebaseAuth == null) {
                        _uiState.value = AuthUiState.Error("Firebase Authentication is unavailable on this device.")
                        return@launch
                    }
                    val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                    val idToken = googleIdTokenCredential.idToken
                    val firebaseCredential = GoogleAuthProvider.getCredential(idToken, null)
                    val authResult = firebaseAuth.signInWithCredential(firebaseCredential).await()
                    val user = authResult.user
                    if (user != null) {
                        _storageLocation.value = StorageLocation.FIREBASE
                        _previousStorageLocation.value = null
                        _returnToSettingsOnBack.value = false
                        _uiState.value = AuthUiState.Success(user)
                    } else {
                        _uiState.value = AuthUiState.Error("Sign-in succeeded but user profile was not returned.")
                    }
                } else {
                    _uiState.value = AuthUiState.Error("Unsupported credential type received.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w(TAG, "Google Sign-in was cancelled by user.", e)
                _uiState.value = AuthUiState.Idle
            } catch (e: NoCredentialException) {
                Log.w(TAG, "No Google credentials found on device.", e)
                _uiState.value = AuthUiState.Error("No Google account found on this device. Please add a Google account and try again.")
            } catch (e: Exception) {
                Log.e(TAG, "Google Sign-in failed", e)
                _uiState.value = AuthUiState.Error(e.localizedMessage ?: "Sign-in failed. Please try again.")
            }
        }
    }

    fun signOut(fromSettings: Boolean = false) {
        val current = _storageLocation.value
        if (fromSettings && current != null) {
            _previousStorageLocation.value = current
            _returnToSettingsOnBack.value = true
        }
        try {
            auth?.signOut()
        } catch (t: Throwable) {
            Log.w(TAG, "Sign-out error", t)
        }
        _storageLocation.value = null
        _uiState.value = AuthUiState.Idle
    }

    override fun onCleared() {
        super.onCleared()
        try {
            auth?.removeAuthStateListener(authStateListener)
        } catch (_: Throwable) {
        }
    }
}
