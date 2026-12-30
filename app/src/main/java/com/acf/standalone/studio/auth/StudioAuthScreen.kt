package com.acf.standalone.studio.auth

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.acf.standalone.R
import com.acf.standalone.auth.AuthRepository
import com.acf.standalone.auth.SessionManager
import com.acf.standalone.studio.core.StudioHaptics
import com.acf.standalone.studio.theme.StudioColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class AuthMode { SIGN_IN, SIGN_UP, RESET }

/**
 * Clean Matte Obsidian + Cyan Auth UI wrapping the existing untouched Supabase
 * [AuthRepository] and [SessionManager]. Zero backend or session breakage.
 */
@Composable
fun StudioAuthScreen(
    context: Context,
    authRepo: AuthRepository,
    session: SessionManager,
    onAuthenticated: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var mode by remember { mutableStateOf(AuthMode.SIGN_IN) }
    var fullName by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var identifier by remember { mutableStateOf(session.lastLoginIdentifier) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var otpSent by remember { mutableStateOf(false) }
    var showPassword by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = StudioColors.TextPrimary,
        unfocusedTextColor = StudioColors.TextPrimary,
        focusedBorderColor = StudioColors.Cyan,
        unfocusedBorderColor = StudioColors.BorderHairline,
        focusedLabelColor = StudioColors.Cyan,
        unfocusedLabelColor = StudioColors.TextMuted,
        focusedContainerColor = StudioColors.SurfaceElevated,
        unfocusedContainerColor = StudioColors.SurfaceElevated,
        cursorColor = StudioColors.Cyan
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StudioColors.BgObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 28.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(Modifier.height(18.dp))

        Image(
            painter = painterResource(id = R.drawable.nexora_icon),
            contentDescription = "NEXORA AI",
            modifier = Modifier
                .size(78.dp)
                .clip(RoundedCornerShape(22.dp))
                .border(1.dp, StudioColors.Cyan.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
        )
        Spacer(Modifier.height(16.dp))
        Text("NEXORA AI", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Video · Photo · Voice · AI Studio",
            fontSize = 12.sp,
            color = StudioColors.TextMuted,
            modifier = Modifier.padding(top = 4.dp)
        )

        Spacer(Modifier.height(26.dp))

        // Segmented Sign In / Create Account tabs
        if (mode != AuthMode.RESET) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(StudioColors.SurfaceCard)
                    .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(14.dp))
                    .padding(4.dp)
            ) {
                listOf(AuthMode.SIGN_IN to "Sign In", AuthMode.SIGN_UP to "Create Account").forEach { (m, label) ->
                    val selected = mode == m
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) StudioColors.Cyan else StudioColors.SurfaceCard)
                            .clickable(enabled = !busy) {
                                StudioHaptics.tap(context)
                                mode = m
                                errorText = null
                            }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            label,
                            color = if (selected) StudioColors.BgObsidian else StudioColors.TextSecondary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Spacer(Modifier.height(20.dp))
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(StudioColors.SurfaceCard)
                .border(1.dp, StudioColors.BorderHairline, RoundedCornerShape(20.dp))
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (mode == AuthMode.SIGN_UP) {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = { fullName = it },
                    label = { Text("Full name") },
                    leadingIcon = { Icon(Icons.Rounded.Person, null, tint = StudioColors.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it.lowercase() },
                    label = { Text("Username") },
                    leadingIcon = { Icon(Icons.Rounded.AlternateEmail, null, tint = StudioColors.TextMuted) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            OutlinedTextField(
                value = identifier,
                onValueChange = { identifier = it },
                label = { Text(if (mode == AuthMode.SIGN_IN) "Email or Username" else "Email address") },
                leadingIcon = { Icon(Icons.Rounded.Email, null, tint = StudioColors.TextMuted) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                shape = RoundedCornerShape(12.dp),
                colors = fieldColors,
                modifier = Modifier.fillMaxWidth()
            )

            if (mode == AuthMode.RESET && otpSent) {
                OutlinedTextField(
                    value = otpCode,
                    onValueChange = { otpCode = it },
                    label = { Text("6-digit OTP code") },
                    leadingIcon = { Icon(Icons.Rounded.Pin, null, tint = StudioColors.TextMuted) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (mode != AuthMode.RESET || otpSent) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text(if (mode == AuthMode.RESET) "New password" else "Password") },
                    leadingIcon = { Icon(Icons.Rounded.Lock, null, tint = StudioColors.TextMuted) },
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = StudioColors.TextMuted
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            if (mode == AuthMode.SIGN_UP || (mode == AuthMode.RESET && otpSent)) {
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it },
                    label = { Text("Confirm password") },
                    leadingIcon = { Icon(Icons.Rounded.VerifiedUser, null, tint = StudioColors.TextMuted) },
                    singleLine = true,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            errorText?.let { err ->
                Text(err, color = StudioColors.Danger, fontSize = 12.sp)
            }

            Button(
                enabled = !busy,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StudioColors.Cyan,
                    contentColor = StudioColors.BgObsidian
                ),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                onClick = {
                    StudioHaptics.tap(context)
                    errorText = null
                    busy = true
                    scope.launch {
                        val res = withContext(Dispatchers.IO) {
                            runCatching {
                                when (mode) {
                                    AuthMode.SIGN_IN -> {
                                        authRepo.signIn(identifier, password)
                                        "SIGNED_IN"
                                    }
                                    AuthMode.SIGN_UP -> {
                                        val signed = authRepo.registerAccount(
                                            fullName, username, identifier, password, confirmPassword
                                        )
                                        if (signed) "SIGNED_IN" else "VERIFY_EMAIL"
                                    }
                                    AuthMode.RESET -> {
                                        if (!otpSent) {
                                            authRepo.sendPasswordResetOtp(identifier)
                                            "OTP_SENT"
                                        } else {
                                            authRepo.verifyOtpAndResetPassword(
                                                identifier, otpCode, password, confirmPassword
                                            )
                                            "RESET_OK"
                                        }
                                    }
                                }
                            }
                        }
                        busy = false
                        res.onSuccess { status ->
                            when (status) {
                                "SIGNED_IN" -> {
                                    StudioHaptics.heavy(context)
                                    onAuthenticated()
                                }
                                "VERIFY_EMAIL" -> {
                                    Toast.makeText(context, "Account created! Confirm email then sign in.", Toast.LENGTH_LONG).show()
                                    mode = AuthMode.SIGN_IN
                                }
                                "OTP_SENT" -> {
                                    otpSent = true
                                    Toast.makeText(context, "OTP sent to your email.", Toast.LENGTH_SHORT).show()
                                }
                                "RESET_OK" -> {
                                    Toast.makeText(context, "Password updated! Please sign in.", Toast.LENGTH_SHORT).show()
                                    otpSent = false
                                    password = ""
                                    confirmPassword = ""
                                    mode = AuthMode.SIGN_IN
                                }
                            }
                        }.onFailure { err ->
                            errorText = err.localizedMessage ?: "Authentication failed."
                        }
                    }
                }
            ) {
                if (busy) {
                    CircularProgressIndicator(
                        color = StudioColors.BgObsidian,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(20.dp)
                    )
                } else {
                    Text(
                        when (mode) {
                            AuthMode.SIGN_IN -> "Sign In"
                            AuthMode.SIGN_UP -> "Create Account"
                            AuthMode.RESET -> if (otpSent) "Reset Password" else "Send OTP Code"
                        },
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (mode == AuthMode.RESET) "Back to Sign In" else "Forgot password?",
                    color = StudioColors.Cyan,
                    fontSize = 12.sp,
                    modifier = Modifier.clickable(enabled = !busy) {
                        StudioHaptics.tap(context)
                        errorText = null
                        otpSent = false
                        mode = if (mode == AuthMode.RESET) AuthMode.SIGN_IN else AuthMode.RESET
                    }.padding(vertical = 4.dp)
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        OutlinedButton(
            enabled = !busy,
            shape = RoundedCornerShape(14.dp),
            border = androidx.compose.foundation.BorderStroke(1.dp, StudioColors.BorderHairline),
            modifier = Modifier.fillMaxWidth().height(46.dp),
            onClick = {
                StudioHaptics.tap(context)
                session.activateOfflineCreatorSession(identifier.ifBlank { "creator@nexora.local" })
                onAuthenticated()
            }
        ) {
            Icon(Icons.Rounded.WifiOff, null, tint = StudioColors.TextSecondary, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(8.dp))
            Text("Continue Offline (Local Studio)", color = StudioColors.TextSecondary, fontSize = 13.sp)
        }
    }
}
