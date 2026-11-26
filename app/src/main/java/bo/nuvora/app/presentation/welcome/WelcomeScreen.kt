package bo.nuvora.app.presentation.welcome

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import bo.nuvora.app.core.designsystem.NuvoraBalanceLogo
import bo.nuvora.app.core.designsystem.NuvoraCard
import bo.nuvora.app.core.designsystem.NuvoraPrimaryButton
import bo.nuvora.app.core.designsystem.NuvoraSecondaryButton
import bo.nuvora.app.core.designsystem.NuvoraTextField
import bo.nuvora.app.core.designsystem.NuvoraThemeTokens
import com.example.R

@Composable
fun WelcomeScreen(
    onStartClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp)
        ) {
            Spacer(modifier = Modifier.height(12.dp))

            NuvoraBalanceLogo(
                size = 96.dp,
                withNavyBadge = true
            )

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = stringResource(R.string.brand_name_upper),
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = stringResource(R.string.brand_descriptor),
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.techGreen,
                    textAlign = TextAlign.Center
                )
                Text(
                    text = stringResource(R.string.brand_slogan),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )
            }

            NuvoraCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    WelcomeFeatureRow(
                        icon = Icons.Outlined.VerifiedUser,
                        title = "Normativa laboral boliviana 2026",
                        subtitle = "Cálculos auditables con bases imponibles, R.M. 088/26, D.S. 21060, Ley 065, Ley 1582 y RC-IVA."
                    )
                    WelcomeFeatureRow(
                        icon = Icons.Outlined.Shield,
                        title = "Privacidad local y sin conexión",
                        subtitle = "Almacenamiento privado en SQLite, respaldos cifrados y exportación directa en PDF y Excel (.xlsx)."
                    )
                }
            }

            NuvoraPrimaryButton(
                text = stringResource(R.string.welcome_start),
                onClick = onStartClick,
                modifier = Modifier.fillMaxWidth(),
                testTag = "welcome_start_button"
            )
        }
    }
}

@Composable
private fun WelcomeFeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    val colors = NuvoraThemeTokens.colors
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = colors.surfaceSecondary,
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = colors.primaryAction,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = colors.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

@Composable
fun LockScreen(
    biometricEnabled: Boolean,
    errorMessage: String?,
    onUnlockWithPin: (String) -> Unit,
    onUnlockWithBiometric: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = NuvoraThemeTokens.colors
    val context = LocalContext.current
    val fragmentActivity = remember(context) { context.findFragmentActivity() }
    var pinInput by remember { mutableStateOf("") }

    val canUseBiometric = remember(biometricEnabled, context) {
        if (!biometricEnabled) false
        else {
            val bm = BiometricManager.from(context)
            bm.canAuthenticate(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.BIOMETRIC_WEAK) ==
                BiometricManager.BIOMETRIC_SUCCESS
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(colors.background)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        NuvoraCard(
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                NuvoraBalanceLogo(size = 56.dp)
                Text(
                    text = "NUVORA bloqueado",
                    style = MaterialTheme.typography.headlineMedium,
                    color = colors.textPrimary
                )
                Text(
                    text = "Ingrese su PIN de acceso para consultar o procesar información laboral y financiera.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center
                )

                NuvoraTextField(
                    value = pinInput,
                    onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pinInput = it },
                    label = "PIN de seguridad",
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                    isError = errorMessage != null,
                    supportingText = errorMessage,
                    testTag = "lock_pin_input"
                )

                NuvoraPrimaryButton(
                    text = "Desbloquear",
                    onClick = { onUnlockWithPin(pinInput) },
                    enabled = pinInput.length >= 4,
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "lock_unlock_button"
                )

                if (canUseBiometric && fragmentActivity != null) {
                    NuvoraSecondaryButton(
                        text = "Usar biometría del dispositivo",
                        icon = Icons.Outlined.Fingerprint,
                        onClick = {
                            val executor = ContextCompat.getMainExecutor(context)
                            val prompt = BiometricPrompt(
                                fragmentActivity,
                                executor,
                                object : BiometricPrompt.AuthenticationCallback() {
                                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                        onUnlockWithBiometric()
                                    }
                                }
                            )
                            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                                .setTitle("Acceso a Nuvora")
                                .setSubtitle("Verifique su identidad para desbloquear las planillas")
                                .setNegativeButtonText("Usar PIN")
                                .build()
                            prompt.authenticate(promptInfo)
                        },
                        modifier = Modifier.fillMaxWidth(),
                        testTag = "lock_biometric_button"
                    )
                }
            }
        }
    }
}

private tailrec fun Context.findFragmentActivity(): FragmentActivity? = when (this) {
    is FragmentActivity -> this
    is ContextWrapper -> baseContext.findFragmentActivity()
    else -> null
}
