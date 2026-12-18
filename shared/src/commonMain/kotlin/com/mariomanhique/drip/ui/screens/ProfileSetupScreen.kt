package com.mariomanhique.drip.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mariomanhique.drip.resources.*
import com.mariomanhique.drip.ui.localizeMessage
import org.jetbrains.compose.resources.stringResource

/** Shown once after a phone sign-up: name, handle, and an email + password for later logins. */
@Composable
fun ProfileSetupScreen(onSubmit: (name: String, handle: String, email: String, password: String, onDone: (String?) -> Unit) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var handle by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var busy by rememberSaveable { mutableStateOf(false) }
    var error by rememberSaveable { mutableStateOf<String?>(null) }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stringResource(Res.string.setup_title), fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 48.dp))
        Text(stringResource(Res.string.setup_sub), color = MaterialTheme.colorScheme.onSurfaceVariant)
        OutlinedTextField(name, { name = it.take(40) }, label = { Text(stringResource(Res.string.auth_name)) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(
            handle,
            { handle = it.lowercase().filter { c -> c in 'a'..'z' || c in '0'..'9' || c == '_' || c == '.' }.take(20) },
            label = { Text(stringResource(Res.string.setup_handle)) },
            prefix = { Text("@") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            email, { email = it }, label = { Text(stringResource(Res.string.auth_email) + " (" + stringResource(Res.string.setup_optional) + ")") }, singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email), modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            password, { password = it }, label = { Text(stringResource(Res.string.auth_password) + " (" + stringResource(Res.string.setup_optional) + ")") }, singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth(),
        )
        error?.let { Text(localizeMessage(it), color = MaterialTheme.colorScheme.error) }
        Button(
            onClick = {
                busy = true
                error = null
                onSubmit(name, handle, email, password) { err ->
                    busy = false
                    error = err
                }
            },
            enabled = !busy && name.isNotBlank() && handle.length >= 3 && (email.isBlank() == password.isEmpty()),
            modifier = Modifier.fillMaxWidth(),
        ) { Text(stringResource(Res.string.setup_continue)) }
    }
}
