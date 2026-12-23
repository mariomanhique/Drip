package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import kotlinx.coroutines.delay
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material3.OutlinedButton
import com.mariomanhique.drip.data.repository.Seed
import com.mariomanhique.drip.ui.DripCoral
import com.mariomanhique.drip.presentation.auth.AuthViewModel
import org.koin.compose.viewmodel.koinViewModel
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.localizeMessage
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun AuthScreen(vm: AuthViewModel = koinViewModel()) {
    var registering by rememberSaveable { mutableStateOf(true) }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var phoneMode by rememberSaveable { mutableStateOf(false) }
    var phone by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf("") }
    val ageOk = true
    var resendTick by remember { mutableStateOf(0) }
    var resendIn by remember { mutableStateOf(0) }
    LaunchedEffect(vm.codeSent, resendTick) {
        if (!vm.codeSent) return@LaunchedEffect
        resendIn = 30
        while (resendIn > 0) { delay(1000); resendIn-- }
    }
    val busy = vm.busy

    MaterialTheme(shapes = MaterialTheme.shapes.copy(extraSmall = RoundedCornerShape(14.dp))) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(
            painterResource(Res.drawable.brand_logo),
            contentDescription = null,
            modifier = Modifier.size(96.dp),
        )
        Spacer(Modifier.height(20.dp))
        Text(
            stringResource(Res.string.auth_tagline),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(12.dp))
        if (phoneMode) {
            if (!vm.codeSent) {
                OutlinedTextField(
                    phone, { phone = it }, label = { Text(stringResource(Res.string.auth_phone)) },
                    placeholder = { Text("+351 912 345 678") }, singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                )
            } else {
                Text(stringResource(Res.string.auth_code_sent, phone), color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedTextField(
                    code, { code = it.filter(Char::isDigit).take(6) }, label = { Text(stringResource(Res.string.auth_code)) },
                    singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            vm.message?.let { Text(localizeMessage(it), color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
            Button(
                enabled = !busy,
                onClick = {
                    vm.consumeMessage()
                    if (vm.codeSent) vm.verifyCode(code) else vm.sendCode(phone, registering, ageOk)
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(if (busy) Res.string.auth_wait else if (vm.codeSent) Res.string.auth_verify else Res.string.auth_send_code)) }
            if (vm.codeSent) TextButton(
                enabled = !busy && resendIn == 0,
                onClick = { vm.consumeMessage(); code = ""; resendTick++; vm.sendCode(phone, registering, ageOk) },
            ) { Text(if (resendIn > 0) stringResource(Res.string.auth_resend_in, resendIn) else stringResource(Res.string.auth_resend)) }
            if (vm.codeSent) TextButton({ vm.consumeMessage(); code = ""; vm.changeNumber() }) { Text(stringResource(Res.string.auth_change_number)) }
            TextButton({ vm.consumeMessage(); vm.changeNumber(); phoneMode = false }) { Text(stringResource(Res.string.auth_other_methods)) }
            return@Column
        }
        if (registering) {
            OutlinedTextField(name, { name = it }, label = { Text(stringResource(Res.string.auth_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        OutlinedTextField(
            email, { email = it }, label = { Text(stringResource(Res.string.auth_email)) }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            password, { password = it }, label = { Text(stringResource(Res.string.auth_password)) }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth(),
        )
        vm.message?.let { Text(localizeMessage(it), color = MaterialTheme.colorScheme.error, fontSize = 14.sp) }
        Button(
            enabled = !busy,
            onClick = {
                vm.consumeMessage()
                when {
                    registering -> vm.signUpEmail(name, email, password, ageOk)
                    // Seeded demo accounts have no email; they still sign in by handle.
                    '@' !in email -> vm.login(email, password)
                    else -> vm.signInEmail(email, password)
                }
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(if (busy) Res.string.auth_wait else if (registering) Res.string.auth_create else Res.string.auth_sign_in)) }
        OutlinedButton(
            enabled = !busy,
            onClick = { vm.consumeMessage(); vm.signInGoogle(registering, ageOk) },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.auth_google)) }
        OutlinedButton(
            enabled = !busy,
            onClick = { vm.consumeMessage(); phoneMode = true },
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.auth_phone_continue)) }
        if (vm.appleSupported) {
            OutlinedButton(
                enabled = !busy,
                onClick = { vm.consumeMessage(); vm.signInApple(registering, ageOk) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text(stringResource(Res.string.auth_apple)) }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(if (registering) Res.string.auth_have_account else Res.string.auth_new_to_drip))
            TextButton({ registering = !registering }) { Text(stringResource(if (registering) Res.string.auth_sign_in else Res.string.auth_register)) }
        }
        val uriHandler = androidx.compose.ui.platform.LocalUriHandler.current
//        Text(stringResource(Res.string.auth_consent, com.mariomanhique.drip.domain.Rules.MIN_AGE), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(Res.string.terms_of_use), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline, modifier = Modifier.clickable { uriHandler.openUri("https://drip-ae9a5.web.app/terms") }.padding(vertical = 6.dp))
            Text("·", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(stringResource(Res.string.privacy_policy), fontSize = 12.sp, color = MaterialTheme.colorScheme.primary, textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline, modifier = Modifier.clickable { uriHandler.openUri("https://drip-ae9a5.web.app/privacy") }.padding(vertical = 6.dp))
        }
//        Text(
//            stringResource(Res.string.auth_demo_hint, Seed.DEMO_PASSWORD),
//            color = MaterialTheme.colorScheme.onSurfaceVariant,
//            fontSize = 12.sp,
//        )
    }
    }
}
