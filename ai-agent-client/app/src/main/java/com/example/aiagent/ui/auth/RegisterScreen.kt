package com.example.aiagent.ui.auth

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle

@Composable
fun RegisterScreen(
    onBackToLogin: () -> Unit,
    viewModel: AuthViewModel,
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    var username by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var password by rememberSaveable { mutableStateOf("") }
    var confirm by rememberSaveable { mutableStateOf("") }

    val passwordMismatch = confirm.isNotBlank() && password != confirm
    val canSubmit = username.isNotBlank() && email.isNotBlank() &&
        password.isNotBlank() && password == confirm

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .imePadding()
            .padding(horizontal = 24.dp)
            .padding(top = 64.dp, bottom = 40.dp),
    ) {
        AuthHeader(
            title = "创建账号",
            subtitle = "填好下面四项，马上开始。",
        )

        Spacer(Modifier.height(32.dp))

        AuthField(
            value = username,
            onValueChange = { username = it },
            placeholder = "用户名",
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(10.dp))

        AuthField(
            value = email,
            onValueChange = { email = it },
            placeholder = "邮箱",
            keyboardType = KeyboardType.Email,
            imeAction = ImeAction.Next,
        )
        Spacer(Modifier.height(10.dp))

        AuthField(
            value = password,
            onValueChange = { password = it },
            placeholder = "密码",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Next,
            visualTransformation = PasswordVisualTransformation(),
        )
        Spacer(Modifier.height(10.dp))

        AuthField(
            value = confirm,
            onValueChange = { confirm = it },
            placeholder = "确认密码",
            keyboardType = KeyboardType.Password,
            imeAction = ImeAction.Done,
            visualTransformation = PasswordVisualTransformation(),
            isError = passwordMismatch,
        )

        if (passwordMismatch) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "两次输入的密码不一致",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        uiState.error?.let { error ->
            Spacer(Modifier.height(10.dp))
            Text(
                text = error,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }

        Spacer(Modifier.height(24.dp))

        AuthPrimaryButton(
            text = "注册",
            enabled = canSubmit,
            loading = uiState.loading,
            onClick = { viewModel.register(username.trim(), email.trim(), password) },
        )

        Spacer(Modifier.height(6.dp))

        AuthSwitchLink(
            prompt = "已经有账号了？",
            action = "返回登录",
            onClick = onBackToLogin,
        )
    }
}
