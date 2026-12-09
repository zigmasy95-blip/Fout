package com.example.ui.lobby

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.ChampagneGold
import com.example.ui.theme.CrimsonPrimary
import com.example.ui.theme.NoirBorder
import com.example.ui.theme.NoirObsidian
import com.example.ui.theme.NoirSurface
import com.example.ui.theme.NoirSurfaceElevated

private val emailRegex = Regex("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")

@Composable
fun InAppRegistrationScreen(
    initialName: String,
    initialEmail: String,
    isBusy: Boolean,
    errorMessage: String?,
    onSubmit: (appName: String, appEmail: String) -> Unit,
    onSignOut: () -> Unit
) {
    var appName by remember(initialName) { mutableStateOf(initialName) }
    var appEmail by remember(initialEmail) { mutableStateOf(initialEmail) }

    val cleanName = appName.trim()
    val cleanEmail = appEmail.trim()
    val isNameValid = cleanName.length in 2..50
    val isEmailValid = cleanEmail.length in 5..120 && emailRegex.matches(cleanEmail)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(NoirObsidian)
    ) {
        AsyncImage(
            model = R.drawable.img_noir_lobby_banner,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Black.copy(alpha = 0.35f), NoirObsidian)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(
                    onClick = onSignOut,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(NoirSurface)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = "تبديل الحساب",
                        tint = Color.White
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(NoirSurfaceElevated)
                    .border(2.dp, ChampagneGold, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Badge,
                    contentDescription = "التسجيل الداخلي",
                    tint = ChampagneGold,
                    modifier = Modifier.size(36.dp)
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "التسجيل الداخلي في مافيا لايف",
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "اختر اسمك داخل الغرف وبريدك الإلكتروني الخاص بالتطبيق قبل بدء اللعب",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 440.dp)
            )

            Spacer(modifier = Modifier.height(24.dp))

            Card(
                colors = CardDefaults.cardColors(containerColor = NoirSurface),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .border(1.dp, NoirBorder, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    OutlinedTextField(
                        value = appName,
                        onValueChange = { if (it.length <= 50) appName = it },
                        label = { Text("الاسم داخل التطبيق") },
                        placeholder = { Text("مثال: القناص الغامض") },
                        leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = ChampagneGold) },
                        singleLine = true,
                        isError = appName.isNotEmpty() && !isNameValid,
                        supportingText = { Text("يظهر هذا الاسم للاعبين في الغرف والدردشة") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("in_app_name_input")
                    )

                    OutlinedTextField(
                        value = appEmail,
                        onValueChange = { if (it.length <= 120) appEmail = it },
                        label = { Text("البريد الإلكتروني الخاص بالتطبيق") },
                        placeholder = { Text("player@example.com") },
                        leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = CrimsonPrimary) },
                        singleLine = true,
                        isError = appEmail.isNotEmpty() && !isEmailValid,
                        supportingText = { Text("يُحفظ في ملفك الخاص ولا يظهر للآخرين") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("in_app_email_input")
                    )

                    if (errorMessage != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = errorMessage,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }

                    Button(
                        onClick = { onSubmit(cleanName, cleanEmail) },
                        enabled = !isBusy && isNameValid && isEmailValid,
                        colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary, contentColor = Color.White),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("complete_in_app_registration_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                color = Color.White,
                                strokeWidth = 2.dp
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("جارٍ الحفظ...")
                        } else {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("إتمام التسجيل والمتابعة", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditInAppProfileSheet(
    initialName: String,
    initialEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSave: (appName: String, appEmail: String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var appName by remember(initialName) { mutableStateOf(initialName) }
    var appEmail by remember(initialEmail) { mutableStateOf(initialEmail) }

    val cleanName = appName.trim()
    val cleanEmail = appEmail.trim()
    val isValid = cleanName.length in 2..50 &&
        cleanEmail.length in 5..120 &&
        emailRegex.matches(cleanEmail)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = NoirSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "تعديل بيانات التسجيل الداخلي",
                style = MaterialTheme.typography.headlineMedium,
                color = ChampagneGold
            )

            OutlinedTextField(
                value = appName,
                onValueChange = { if (it.length <= 50) appName = it },
                label = { Text("الاسم داخل التطبيق") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null, tint = ChampagneGold) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = appEmail,
                onValueChange = { if (it.length <= 120) appEmail = it },
                label = { Text("البريد الإلكتروني الخاص بالتطبيق") },
                leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null, tint = CrimsonPrimary) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = { onSave(cleanName, cleanEmail) },
                enabled = !isBusy && isValid,
                colors = ButtonDefaults.buttonColors(containerColor = CrimsonPrimary, contentColor = Color.White),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text("حفظ التعديلات", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
