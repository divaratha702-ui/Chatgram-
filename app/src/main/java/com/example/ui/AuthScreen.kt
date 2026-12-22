package com.example.ui

import androidx.compose.animation.core.EaseInOutSine
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOut
import com.example.data.UserAccount
import com.example.ui.theme.SyneBrandFamily
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

data class PendingLoginCredentials(
    val usernameId: String = "",
    val passcode: String = ""
)

@Composable
private fun AnimatedNeonOrbsBackdrop(modifier: Modifier = Modifier) {
    val infinite = rememberInfiniteTransition(label = "login_orbs")
    val phaseA by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase_a"
    )
    val phaseB by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = EaseInOutSine),
            repeatMode = RepeatMode.Restart
        ),
        label = "orb_phase_b"
    )
    val pulse by infinite.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "orb_pulse"
    )

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0xFF1A1A20),
                        Color(0xFF131318),
                        Color(0xFF181820)
                    )
                )
            )
    ) {
        val w = size.width
        val h = size.height

        fun drawNeonSphere(
            center: Offset,
            radius: Float,
            topRightGlow: Color,
            bottomLeftGlow: Color,
            coreDark: Color = Color(0xFF0A0A10)
        ) {
            // Soft outer aura
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(topRightGlow.copy(alpha = 0.24f), Color.Transparent),
                    center = center,
                    radius = radius * 1.45f
                ),
                center = center,
                radius = radius * 1.45f
            )
            // Sphere base dark core
            drawCircle(
                color = coreDark,
                center = center,
                radius = radius
            )
            // Top-right neon rim glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        topRightGlow.copy(alpha = 0.92f),
                        topRightGlow.copy(alpha = 0.40f),
                        Color.Transparent
                    ),
                    center = Offset(center.x + radius * 0.48f, center.y - radius * 0.48f),
                    radius = radius * 1.05f
                ),
                center = center,
                radius = radius
            )
            // Bottom-left neon rim glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        bottomLeftGlow.copy(alpha = 0.88f),
                        bottomLeftGlow.copy(alpha = 0.35f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - radius * 0.52f, center.y + radius * 0.48f),
                    radius = radius * 1.05f
                ),
                center = center,
                radius = radius
            )
            // Inner shadow vignette for 3D depth
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        Color(0xFF08080E).copy(alpha = 0.85f),
                        Color.Transparent
                    ),
                    center = Offset(center.x - radius * 0.1f, center.y - radius * 0.1f),
                    radius = radius * 0.72f
                ),
                center = center,
                radius = radius
            )
        }

        // Large Top-Left Hero Orb
        drawNeonSphere(
            center = Offset(
                x = w * 0.22f + cos(phaseA) * 18.dp.toPx(),
                y = h * 0.16f + sin(phaseA) * 22.dp.toPx()
            ),
            radius = minOf(w, h) * 0.27f * pulse,
            topRightGlow = Color(0xFF10F296),
            bottomLeftGlow = Color(0xFFFF1B6B)
        )

        // Large Bottom-Right Hero Orb
        drawNeonSphere(
            center = Offset(
                x = w * 0.78f + sin(phaseB) * 20.dp.toPx(),
                y = h * 0.83f + cos(phaseB) * 18.dp.toPx()
            ),
            radius = minOf(w, h) * 0.28f * (2f - pulse),
            topRightGlow = Color(0xFF2563EB),
            bottomLeftGlow = Color(0xFF06D6A0),
            coreDark = Color(0xFF0E2942)
        )

        // Floating Accent Orbs
        drawNeonSphere(
            center = Offset(
                x = w * 0.90f + cos(phaseA + 1.2f) * 10.dp.toPx(),
                y = h * 0.25f + sin(phaseB) * 14.dp.toPx()
            ),
            radius = 15.dp.toPx(),
            topRightGlow = Color(0xFF38BDF8),
            bottomLeftGlow = Color(0xFF10B981)
        )

        drawNeonSphere(
            center = Offset(
                x = w * 0.08f + sin(phaseB + 0.8f) * 12.dp.toPx(),
                y = h * 0.44f + cos(phaseA) * 16.dp.toPx()
            ),
            radius = 19.dp.toPx(),
            topRightGlow = Color(0xFF34D399),
            bottomLeftGlow = Color(0xFFEC4899)
        )

        drawNeonSphere(
            center = Offset(
                x = w * 0.86f + cos(phaseB + 2.1f) * 12.dp.toPx(),
                y = h * 0.56f + sin(phaseA + 1.5f) * 14.dp.toPx()
            ),
            radius = 20.dp.toPx(),
            topRightGlow = Color(0xFF22D3EE),
            bottomLeftGlow = Color(0xFFF43F5E)
        )

        drawNeonSphere(
            center = Offset(
                x = w * 0.11f + sin(phaseA + 2.4f) * 10.dp.toPx(),
                y = h * 0.88f + cos(phaseB + 1.0f) * 12.dp.toPx()
            ),
            radius = 16.dp.toPx(),
            topRightGlow = Color(0xFF60A5FA),
            bottomLeftGlow = Color(0xFF2DD4BF)
        )
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: (PendingLoginCredentials) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var usernameInput by remember { mutableStateOf("") }
    var passcodeInput by remember { mutableStateOf("") }
    var showPasscode by remember { mutableStateOf(false) }
    var cardVisible by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        cardVisible = true
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isLoading = false
                onAuthSuccess(PendingLoginCredentials())
            },
            onUnauthenticated = {
                isLoading = false
            },
            scope = scope
        )
    }

    val cardAlpha by animateFloatAsState(
        targetValue = if (cardVisible) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "login_card_alpha"
    )
    val cardOffsetY by animateFloatAsState(
        targetValue = if (cardVisible) 0f else 48f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "login_card_offset"
    )

    val glassFieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedBorderColor = Color(0xFF2DD4BF),
        unfocusedBorderColor = Color.White.copy(alpha = 0.42f),
        focusedLabelColor = Color(0xFF2DD4BF),
        unfocusedLabelColor = Color.White.copy(alpha = 0.72f),
        focusedPlaceholderColor = Color.White.copy(alpha = 0.48f),
        unfocusedPlaceholderColor = Color.White.copy(alpha = 0.48f),
        focusedLeadingIconColor = Color(0xFF2DD4BF),
        unfocusedLeadingIconColor = Color.White.copy(alpha = 0.72f),
        focusedTrailingIconColor = Color(0xFF2DD4BF),
        unfocusedTrailingIconColor = Color.White.copy(alpha = 0.72f),
        cursorColor = Color(0xFF2DD4BF),
        focusedContainerColor = Color.White.copy(alpha = 0.05f),
        unfocusedContainerColor = Color.White.copy(alpha = 0.03f)
    )

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedNeonOrbsBackdrop()

        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .widthIn(max = 460.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Frosted Neon Glass Login Card
            Surface(
                shape = RoundedCornerShape(30.dp),
                color = Color(0xFF1A1B24).copy(alpha = 0.58f),
                border = BorderStroke(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.55f),
                            Color(0xFF2DD4BF).copy(alpha = 0.30f),
                            Color.White.copy(alpha = 0.22f)
                        )
                    )
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        alpha = cardAlpha
                        translationY = cardOffsetY
                    }
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.5.dp,
                                    brush = Brush.linearGradient(
                                        listOf(Color(0xFF2DD4BF), Color(0xFF8B5CF6))
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                )
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.chatgram_brand_logo),
                                contentDescription = "Chato Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Column {
                            Text(
                                text = "CHATO",
                                fontFamily = SyneBrandFamily,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 26.sp,
                                letterSpacing = 2.5.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Welcome back, sign in to continue",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedTextField(
                        value = usernameInput,
                        onValueChange = {
                            usernameInput = it.lowercase()
                                .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }
                                .take(24)
                        },
                        label = { Text("User Name (@id)") },
                        placeholder = { Text("Enter username") },
                        leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                        trailingIcon = { Icon(Icons.Outlined.PersonOutline, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Next
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_username_input")
                    )

                    OutlinedTextField(
                        value = passcodeInput,
                        onValueChange = { passcodeInput = it.take(32) },
                        label = { Text("Password") },
                        placeholder = { Text("Min 4 characters") },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPasscode = !showPasscode }) {
                                Icon(
                                    imageVector = if (showPasscode) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPasscode) "Hide password" else "Show password"
                                )
                            }
                        },
                        visualTransformation = if (showPasscode) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done
                        ),
                        singleLine = true,
                        shape = RoundedCornerShape(16.dp),
                        colors = glassFieldColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("login_password_input")
                    )

                    if (!errorMessage.isNullOrBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.92f),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage!!,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            val pending = PendingLoginCredentials(
                                usernameId = usernameInput.trim(),
                                passcode = passcodeInput.trim()
                            )
                            onGoogleSignInClicked(
                                context = context,
                                credentialManager = credentialManager,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess(pending)
                                },
                                onAuthError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                },
                                scope = scope,
                                onAuthCancelled = {
                                    isLoading = false
                                    errorMessage = "Sign-in was cancelled. Select a Google account (or if using a GitHub APK, register the build SHA-1 in Firebase Console)."
                                }
                            )
                        },
                        enabled = !isLoading,
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = PaddingValues(0.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.Transparent,
                            contentColor = Color.White,
                            disabledContainerColor = Color.Transparent,
                            disabledContentColor = Color.White.copy(alpha = 0.6f)
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("google_sign_in_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(RoundedCornerShape(16.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF0F4C5C),
                                            Color(0xFF136F63),
                                            Color(0xFF1D4ED8).copy(alpha = 0.85f)
                                        )
                                    )
                                )
                                .border(
                                    width = 1.dp,
                                    color = Color(0xFF2DD4BF).copy(alpha = 0.55f),
                                    shape = RoundedCornerShape(16.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(22.dp),
                                    color = Color.White,
                                    strokeWidth = 2.5.dp
                                )
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.Center
                                ) {
                                    Icon(
                                        Icons.Filled.Security,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                        tint = Color.White
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = stringResource(R.string.sign_in_google),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = "New accounts are queued in the Admin Console until approved by the owner.",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.68f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
fun ApprovalGateScreen(
    userAccount: UserAccount,
    isBusy: Boolean,
    onSubmitRequest: (String, String, String, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var displayName by remember(userAccount.displayName) { mutableStateOf(userAccount.displayName) }
    var handle by remember(userAccount.handle) { mutableStateOf(userAccount.handle) }
    var passcode by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var showPass by remember { mutableStateOf(false) }

    val isRejected = userAccount.approvalStatus == "rejected"

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        AnimatedNeonOrbsBackdrop()

        Column(
            modifier = Modifier
                .safeDrawingPadding()
                .widthIn(max = 480.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Surface(
                shape = CircleShape,
                color = if (isRejected) MaterialTheme.colorScheme.errorContainer
                else Color(0xFF136F63).copy(alpha = 0.35f),
                border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.5f)),
                modifier = Modifier.size(72.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.HourglassTop,
                        contentDescription = null,
                        tint = if (isRejected) MaterialTheme.colorScheme.onErrorContainer else Color(0xFF2DD4BF),
                        modifier = Modifier.size(34.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = if (isRejected) "Access Not Approved" else "Waiting for Admin Approval",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            if (userAccount.email.isNotBlank()) {
                Spacer(modifier = Modifier.height(6.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(50)
                    )
                ) {
                    Text(
                        text = "Signed in as ${userAccount.email}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFFE6DCFF),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = if (isRejected) {
                    "Your request for @${userAccount.handle} was declined by the Admin."
                } else {
                    "Your @${userAccount.handle} request is live in the Admin Console. Sign in with the Admin account (${com.example.data.ChatgramRepository.ADMIN_EMAIL}) to approve it, or tap Sign Out below to switch accounts."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.78f),
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(20.dp))

            Surface(
                shape = RoundedCornerShape(26.dp),
                color = Color(0xFF1A1B24).copy(alpha = 0.68f),
                border = BorderStroke(
                    1.dp,
                    Brush.linearGradient(
                        listOf(
                            Color.White.copy(alpha = 0.45f),
                            Color(0xFF2DD4BF).copy(alpha = 0.30f)
                        )
                    )
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                val gateFieldColors = OutlinedTextFieldDefaults.colors(
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedBorderColor = Color(0xFF2DD4BF),
                    unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                    focusedLabelColor = Color(0xFF2DD4BF),
                    unfocusedLabelColor = Color.White.copy(alpha = 0.72f),
                    focusedLeadingIconColor = Color(0xFF2DD4BF),
                    unfocusedLeadingIconColor = Color.White.copy(alpha = 0.72f),
                    focusedTrailingIconColor = Color(0xFF2DD4BF),
                    unfocusedTrailingIconColor = Color.White.copy(alpha = 0.72f),
                    cursorColor = Color(0xFF2DD4BF)
                )
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Confirm Your Username & Passcode",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color(0xFF2DD4BF)
                    )

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(50) },
                        label = { Text("Display Name") },
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        singleLine = true,
                        colors = gateFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = handle,
                        onValueChange = {
                            handle = it.lowercase()
                                .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }
                                .take(24)
                        },
                        label = { Text("Desired @id") },
                        leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                        singleLine = true,
                        colors = gateFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = passcode,
                        onValueChange = { passcode = it.take(32) },
                        label = { Text("Passcode / Password") },
                        placeholder = { Text("Min 4 characters") },
                        supportingText = {
                            if (passcode.length < 4) {
                                Text(
                                    "Enter at least 4 characters to update your request",
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            }
                        },
                        leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                        trailingIcon = {
                            IconButton(onClick = { showPass = !showPass }) {
                                Icon(
                                    if (showPass) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                                    contentDescription = if (showPass) "Hide passcode" else "Show passcode"
                                )
                            }
                        },
                        visualTransformation = if (showPass) VisualTransformation.None else PasswordVisualTransformation(),
                        singleLine = true,
                        colors = gateFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it.take(200) },
                        label = { Text("Note for Admin (optional)") },
                        singleLine = true,
                        colors = gateFieldColors,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onSubmitRequest(displayName, handle, passcode, note) },
                        enabled = !isBusy && displayName.isNotBlank() && handle.length >= 3 && passcode.length >= 4,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF136F63),
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("submit_access_request_button")
                    ) {
                        Text("Update Access Request")
                    }

                    OutlinedButton(
                        onClick = { signOut(credentialManager = credentialManager, scope = scope) },
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Out")
                    }
                }
            }
        }
    }
}
