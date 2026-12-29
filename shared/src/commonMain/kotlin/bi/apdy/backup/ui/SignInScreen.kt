package bi.apdy.backup.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.backhandler.BackHandler
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import bi.apdy.backup.data.remote.toUserMessage
import bi.apdy.backup.data.repository.BillingRepository
import bi.apdy.backup.ui.components.*
import kotlinx.coroutines.launch
import bi.apdy.backup.ui.theme.Tw
import bi.apdy.backup.ui.theme.VaultBrush
import bi.apdy.backup.viewmodel.AuthViewModel
import bi.apdy.backup.viewmodel.LoginStep

/** Multi-step sign-in, matching the web Login page (dark split layout, mobile column). */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SignInScreen(authViewModel: AuthViewModel, billingRepository: BillingRepository) {
    val state by authViewModel.login.collectAsState()
    val step = state.step

    SystemBarIcons(darkBackground = true)
    BackHandler(enabled = step != LoginStep.Password) { authViewModel.restartSignIn() }

    Box(Modifier.fillMaxSize().background(Tw.Gray900)) {
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 24.dp)
        ) {
            HeroCard()
            Spacer(Modifier.height(32.dp))

            Text(if (step == LoginStep.Register) "GET STARTED" else "WELCOME BACK", color = Tw.Indigo400, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text(
                when (step) {
                    is LoginStep.MasterKey -> "Complete secure sign in"
                    LoginStep.ForgotPassword -> "Reset your password"
                    LoginStep.Register -> "Create your workspace"
                    else -> "Sign in to your account"
                },
                color = Color.White,
                fontSize = 24.sp,
                lineHeight = 30.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(10.dp))
            Text(
                when (step) {
                    is LoginStep.MasterKey -> "Verify your master key to continue."
                    LoginStep.ForgotPassword -> "We will email you a link to set a new password."
                    LoginStep.Register -> "You'll be the Super Admin of your team. After signing in, choose a plan to unlock it."
                    else -> "Enter your credentials to access your vault."
                },
                color = Tw.Slate400,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(28.dp))

            state.error?.let {
                Banner(it, BannerKind.Error, dark = false)
                Spacer(Modifier.height(20.dp))
            }
            state.info?.let {
                Banner(it, BannerKind.Success)
                Spacer(Modifier.height(20.dp))
            }

            when (step) {
                LoginStep.Password -> PasswordStep(authViewModel, state.loading)
                LoginStep.ForgotPassword -> ForgotPasswordStep(authViewModel, state.loading)
                LoginStep.Register -> RegisterStep(authViewModel, billingRepository)
                is LoginStep.Setup -> SetupStep(authViewModel, step, state.loading)
                is LoginStep.TwoFactor -> TwoFactorStep(authViewModel, step, state.loading)
                is LoginStep.MasterKey -> MasterKeyStep(authViewModel, step, state.loading)
                is LoginStep.WaitingForApproval -> WaitingStep(authViewModel, step)
            }
        }
    }
}

@Composable
private fun HeroCard() {
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(VaultBrush.Hero)
    ) {
        Box(
            Modifier.matchParentSize().background(
                Brush.radialGradient(
                    listOf(Color(0x3D60A5FA), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(80f, 60f),
                    radius = 500f
                )
            )
        )
        Column(Modifier.padding(24.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(Color.White.copy(alpha = 0.1f))
                        .border(1.dp, Color.White.copy(alpha = 0.15f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(VaultIcons.Shield, null, tint = Color.White, modifier = Modifier.size(22.dp))
                }
                Spacer(Modifier.width(12.dp))
                Text("Vault", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
            }
            Spacer(Modifier.height(28.dp))
            Text("Your credentials,", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
            Text("protected.", color = Tw.Blue300, fontSize = 24.sp, fontWeight = FontWeight.Bold, lineHeight = 28.sp)
            Spacer(Modifier.height(12.dp))
            Text(
                "Accounts, passwords, and backup codes stay organized in one place.",
                color = Color(0xBFDBEAFE),
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
            Spacer(Modifier.height(16.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(22.dp).clip(CircleShape).background(Tw.Emerald400.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(VaultIcons.Check, null, tint = Tw.Emerald300, modifier = Modifier.size(12.dp))
                }
                Spacer(Modifier.width(10.dp))
                Text("End-to-end protected access", color = Color(0xE6DBEAFE), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun PasswordStep(vm: AuthViewModel, loading: Boolean) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        DarkTextField(
            value = email,
            onValueChange = { email = it.trim() },
            label = "Email address",
            placeholder = "name@company.com",
            leadingIcon = VaultIcons.Mail,
            keyboardType = KeyboardType.Email
        )
        DarkTextField(
            value = password,
            onValueChange = { password = it },
            label = "Password",
            placeholder = "Enter your password",
            leadingIcon = VaultIcons.Lock,
            isPassword = true
        )
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
            TextLink("Forgot password?", onClick = vm::showForgotPassword, color = Tw.Indigo300)
        }
        PrimaryButton(
            text = "Sign in",
            onClick = { vm.login(email, password) },
            loading = loading,
            loadingText = "Signing in...",
            trailingIcon = VaultIcons.ArrowRight
        )
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("New to Vault? ", color = Tw.Slate400, fontSize = 13.sp)
            TextLink("Create an account", onClick = vm::showRegister, color = Tw.Indigo300)
        }
    }
}

@Composable
private fun RegisterStep(vm: AuthViewModel, repository: BillingRepository) {
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    fun submit() {
        error = when {
            name.trim().length < 2 -> "Enter your full name."
            !email.contains('@') || !email.substringAfter('@').contains('.') -> "Enter a valid email address."
            password.length < 10 || password.none(Char::isLetter) || password.none(Char::isDigit) ->
                "Use at least 10 characters with letters and numbers."
            password != confirm -> "The passwords don't match."
            else -> null
        }
        if (error != null) return
        scope.launch {
            loading = true
            try {
                repository.register(name, email, password)
                vm.showSignInInfo("Your account is ready. Sign in, secure it with two-factor authentication, then choose a plan.")
            } catch (e: Exception) {
                error = e.toUserMessage("Could not create your account. Try again.")
            } finally {
                loading = false
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        error?.let { Banner(it, BannerKind.Error, dark = false) }
        DarkTextField(
            value = name,
            onValueChange = { name = it.take(80) },
            label = "Full name",
            placeholder = "Your full name",
            leadingIcon = VaultIcons.User
        )
        DarkTextField(
            value = email,
            onValueChange = { email = it.trim() },
            label = "Email address",
            placeholder = "name@company.com",
            leadingIcon = VaultIcons.Mail,
            keyboardType = KeyboardType.Email
        )
        DarkTextField(
            value = password,
            onValueChange = { password = it.take(72) },
            label = "Password",
            placeholder = "At least 10 characters",
            leadingIcon = VaultIcons.Lock,
            isPassword = true
        )
        DarkTextField(
            value = confirm,
            onValueChange = { confirm = it.take(72) },
            label = "Confirm password",
            placeholder = "Repeat your password",
            leadingIcon = VaultIcons.Lock,
            isPassword = true
        )
        PrimaryButton(
            text = "Create account",
            onClick = ::submit,
            loading = loading,
            loadingText = "Creating account...",
            trailingIcon = VaultIcons.ArrowRight
        )
        BackToSignIn(vm)
    }
}

@Composable
private fun ForgotPasswordStep(vm: AuthViewModel, loading: Boolean) {
    var email by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        DarkTextField(
            value = email,
            onValueChange = { email = it.trim() },
            label = "Email address",
            placeholder = "name@company.com",
            leadingIcon = VaultIcons.Mail,
            keyboardType = KeyboardType.Email
        )
        PrimaryButton("Send reset link", onClick = { vm.requestPasswordReset(email) }, loading = loading, loadingText = "Sending...")
        BackToSignIn(vm)
    }
}

@Composable
private fun SetupStep(vm: AuthViewModel, step: LoginStep.Setup, loading: Boolean) {
    var code by remember(step.totpSetup, step.emailCodeSent) { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Set up two-factor authentication", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            "Configure an authenticator app or email verification before continuing.",
            color = Tw.Slate400,
            fontSize = 13.sp,
            lineHeight = 19.sp
        )
        if (step.totpSetup == null) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlineButton(
                    "Authenticator app",
                    onClick = vm::startTotpSetup,
                    modifier = Modifier.weight(1f),
                    borderColor = Tw.Indigo500.copy(alpha = 0.4f),
                    contentColor = Tw.Indigo300,
                    background = Tw.Indigo500.copy(alpha = 0.1f),
                    enabled = !loading,
                    height = 56.dp
                )
                OutlineButton(
                    "Email OTP",
                    onClick = vm::startEmailSetup,
                    modifier = Modifier.weight(1f),
                    borderColor = Tw.Slate700,
                    contentColor = Tw.Slate200,
                    background = Tw.Slate800,
                    enabled = !loading,
                    height = 56.dp
                )
            }
        } else {
            TotpEnrollment(step.totpSetup.qrCodeDataUrl, step.totpSetup.manualKey)
        }
        if (step.totpSetup != null || step.emailCodeSent) {
            CodeField(code, { code = it }, placeholder = if (step.emailCodeSent) "Email 6-digit code" else "6-digit code")
            PrimaryButton(
                if (step.emailCodeSent) "Verify email" else "Verify and enable",
                onClick = { vm.verifySetupCode(code) },
                enabled = code.length == 6,
                loading = loading
            )
        }
        BackToSignIn(vm)
    }
}

@Composable
private fun TwoFactorStep(vm: AuthViewModel, step: LoginStep.TwoFactor, loading: Boolean) {
    var code by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text("Two-factor verification", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text(
            when {
                step.emailEnabled && step.totpEnabled -> "Enter an email or authenticator code, or a backup code."
                step.emailEnabled -> "Enter the code sent to your email."
                else -> "Enter a code from your authenticator app, or a backup code."
            },
            color = Tw.Slate400,
            fontSize = 13.sp
        )
        if (step.emailEnabled) {
            TextLink("Send email code", onClick = vm::sendLoginEmailCode)
        }
        CodeField(code, { code = it }, placeholder = "Code", digitsOnly = false, maxLength = 12)
        PrimaryButton("Verify", onClick = { vm.submitTwoFactor(code) }, enabled = code.isNotBlank(), loading = loading)
        BackToSignIn(vm)
    }
}

@Composable
private fun MasterKeyStep(vm: AuthViewModel, step: LoginStep.MasterKey, loading: Boolean) {
    var masterKey by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Column {
            Text(
                if (step.setupRequired) "Create your master key" else "Enter your master key",
                color = Color.White,
                fontSize = 17.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Text(
                if (step.setupRequired) {
                    "Set a master key to protect Super Admin access. Use at least 12 characters and do not reuse your account password."
                } else {
                    "Your password and two-factor code are verified. Enter your master key to finish signing in."
                },
                color = Tw.Slate400,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }
        DarkTextField(
            value = masterKey,
            onValueChange = { masterKey = it.take(72) },
            label = if (step.setupRequired) "New master key" else "Master key",
            placeholder = if (step.setupRequired) "Create a strong master key" else "Enter your master key",
            leadingIcon = VaultIcons.Key,
            isPassword = true
        )
        if (step.setupRequired) {
            DarkTextField(
                value = confirm,
                onValueChange = { confirm = it.take(72) },
                label = "Confirm master key",
                placeholder = "Re-enter your master key",
                leadingIcon = VaultIcons.Key,
                isPassword = true
            )
        }
        PrimaryButton(
            if (step.setupRequired) "Set master key and continue" else "Continue to Vault",
            onClick = { vm.submitMasterKey(masterKey, if (step.setupRequired) confirm else null) },
            enabled = masterKey.isNotEmpty() && (!step.setupRequired || confirm.isNotEmpty()),
            loading = loading,
            loadingText = "Verifying..."
        )
        BackToSignIn(vm, "Start sign-in again")
    }
}

@Composable
private fun WaitingStep(vm: AuthViewModel, step: LoginStep.WaitingForApproval) {
    Column(
        Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Text("Waiting for approval", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("Share this number with the approver.", color = Tw.Slate400, fontSize = 13.sp)
        Box(
            Modifier
                .size(112.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Tw.Indigo500.copy(alpha = 0.1f))
                .border(1.dp, Tw.Indigo400.copy(alpha = 0.3f), RoundedCornerShape(24.dp)),
            contentAlignment = Alignment.Center
        ) {
            Text(step.userNumber?.toString() ?: "—", color = Tw.Indigo300, fontSize = 40.sp, fontWeight = FontWeight.Black)
        }
        Row {
            Text("Expires in ", color = Tw.Slate400, fontSize = 13.sp)
            Text("${step.remainingSeconds}s", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        }
        val fraction = (step.remainingSeconds.toFloat() / step.totalSeconds).coerceIn(0f, 1f)
        Box(Modifier.fillMaxWidth().height(6.dp).clip(CircleShape).background(Tw.Slate800)) {
            Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().clip(CircleShape).background(VaultBrush.Logo))
        }
        BackToSignIn(vm, "Cancel and start again")
    }
}

@Composable
private fun BackToSignIn(vm: AuthViewModel, text: String = "Back to sign in") {
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        TextLink(text, onClick = vm::restartSignIn, color = Tw.Slate400)
    }
}
