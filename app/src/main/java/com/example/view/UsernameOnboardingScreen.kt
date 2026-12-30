package com.example.view

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import com.example.ui.theme.LocalThemeIsDark
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ui.theme.*
import com.example.viewmodel.GermanLingoViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsernameOnboardingScreen(
    viewModel: GermanLingoViewModel,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    var usernameInput by remember { mutableStateOf("") }
    val focusManager = LocalFocusManager.current
    val isDark = LocalThemeIsDark.current
    var selectedAvatar by remember { mutableStateOf("male") }

    // Validation helper
    val trimmed = usernameInput.trim()
    val isValidLength = trimmed.length in 3..20
    val isValidChars = trimmed.matches("^[a-zA-Z0-9_.]+$".toRegex())
    val isValid = isValidLength && isValidChars

    val primaryColor = if (isDark) DuoDarkText else DuoSlate
    val secondaryColor = DuoGray
    val bgColor = if (isDark) DuoDarkBg else DuoNaturalBg
    val cardBg = if (isDark) DuoDarkCard else DuoSoftGray

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // SprachX Symbol
            Image(
                painter = painterResource(id = R.drawable.sprachix_symbol),
                contentDescription = "SprachX Onboarding Symbol",
                modifier = Modifier
                    .size(120.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .testTag("onboarding_symbol_image"),
                contentScale = ContentScale.Fit
            )

            Spacer(modifier = Modifier.height(24.dp))

            // Welcome Header
            Text(
                text = "Welcome to SprachX",
                fontSize = 28.sp,
                fontWeight = FontWeight.Black,
                color = primaryColor,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("onboarding_welcome_title")
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Subtitle description
            Text(
                text = "Choose your username to personalize your learning experience.",
                fontSize = 15.sp,
                color = secondaryColor,
                textAlign = TextAlign.Center,
                lineHeight = 22.sp,
                modifier = Modifier
                    .padding(horizontal = 8.dp)
                    .testTag("onboarding_welcome_subtitle")
            )

            Spacer(modifier = Modifier.height(32.dp))

            // Custom Styled Username Card
            Card(
                colors = CardDefaults.cardColors(containerColor = cardBg),
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = if (usernameInput.isEmpty()) {
                            if (isDark) DuoDarkBorder else DuoLightGray
                        } else if (isValid) {
                            DuoGreen
                        } else {
                            DuoRed
                        },
                        shape = RoundedCornerShape(20.dp)
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    Text(
                        text = "USERNAME",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        color = DuoGray,
                        letterSpacing = 1.sp
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    TextField(
                        value = usernameInput,
                        onValueChange = { input ->
                            // Filter input: avoid spaces/newlines immediately
                            if (!input.contains(" ") && !input.contains("\n")) {
                                usernameInput = input
                            }
                        },
                        placeholder = {
                            Text(
                                text = "e.g., language_pro.123",
                                color = DuoGray.copy(alpha = 0.6f)
                            )
                        },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            disabledIndicatorColor = Color.Transparent,
                            focusedTextColor = primaryColor,
                            unfocusedTextColor = primaryColor
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Ascii,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = { focusManager.clearFocus() }
                        ),
                        trailingIcon = {
                            if (usernameInput.isNotEmpty()) {
                                if (isValid) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Valid Username",
                                        tint = DuoGreen
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Invalid Username",
                                        tint = DuoRed
                                    )
                                }
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("onboarding_username_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            // Live Validation Guidelines
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                RuleIndicator(
                    text = "3 to 20 characters in length",
                    checked = isValidLength,
                    active = usernameInput.isNotEmpty()
                )
                RuleIndicator(
                    text = "Only letters, numbers, underscores (_), and periods (.)",
                    checked = isValidChars,
                    active = usernameInput.isNotEmpty()
                )
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = "CHOOSE YOUR AVATAR",
                fontSize = 11.sp,
                fontWeight = FontWeight.Black,
                color = DuoGray,
                letterSpacing = 1.sp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp)
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Male avatar card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = 2.dp,
                            color = if (selectedAvatar == "male") DuoGreen else Color.Transparent,
                            shape = RoundedCornerShape(16.dp)
                        ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedAvatar == "male") {
                            if (isDark) DuoGreen.copy(alpha = 0.15f) else DuoGreen.copy(alpha = 0.08f)
                        } else cardBg
                    ),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { selectedAvatar = "male" }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = "👨", fontSize = 36.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Male",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedAvatar == "male") DuoGreen else primaryColor
                        )
                    }
                }

                // Female avatar card
                Card(
                    modifier = Modifier
                        .weight(1f)
                        .border(
                            width = 2.dp,
                            color = if (selectedAvatar == "female") DuoGreen else Color.Transparent,
                            shape = RoundedCornerShape(16.dp)
                        ),
                    colors = CardDefaults.cardColors(
                        containerColor = if (selectedAvatar == "female") {
                            if (isDark) DuoGreen.copy(alpha = 0.15f) else DuoGreen.copy(alpha = 0.08f)
                        } else cardBg
                    ),
                    shape = RoundedCornerShape(16.dp),
                    onClick = { selectedAvatar = "female" }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(text = "👩", fontSize = 36.sp)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Female",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedAvatar == "female") DuoGreen else primaryColor
                        )
                    }
                }
            }
        }

        // Action Button fixed at the bottom with standard insets padding
        Button(
            onClick = {
                if (isValid) {
                    viewModel.saveProfileMetadata(trimmed)
                    viewModel.setProfileAvatar(selectedAvatar)
                    onContinue()
                }
            },
            enabled = isValid,
            colors = ButtonDefaults.buttonColors(
                containerColor = DuoGreen,
                disabledContainerColor = if (isDark) DuoDarkBorder else DuoLightGray
            ),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .testTag("onboarding_continue_button")
        ) {
            Text(
                text = "Continue",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = if (isValid) Color.White else DuoGray
            )
        }
    }
}

@Composable
fun RuleIndicator(
    text: String,
    checked: Boolean,
    active: Boolean
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Start,
        modifier = Modifier.fillMaxWidth()
    ) {
        val color = if (!active) {
            DuoGray.copy(alpha = 0.7f)
        } else if (checked) {
            DuoGreen
        } else {
            DuoRed
        }

        Text(
            text = if (checked && active) "✓" else "•",
            color = color,
            fontWeight = FontWeight.Black,
            fontSize = 14.sp,
            modifier = Modifier.width(16.dp)
        )

        Text(
            text = text,
            fontSize = 12.sp,
            color = if (!active) DuoGray else color,
            fontWeight = if (active) FontWeight.Medium else FontWeight.Normal
        )
    }
}
