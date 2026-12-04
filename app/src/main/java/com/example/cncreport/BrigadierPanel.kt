package com.example.cncreport

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val BRIGADIER_EMAIL = "zoger282@gmail.com"

@Composable
fun BrigadierPanel(modifier: Modifier = Modifier) {
    val auth = remember { FirebaseAuth.getInstance() }
    var isBrigadier by remember {
        mutableStateOf(
            auth.currentUser?.email.equals(BRIGADIER_EMAIL, ignoreCase = true)
        )
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        if (isBrigadier) {
            BrigadierAuthorizedContent(
                onLogout = {
                    auth.signOut()
                    isBrigadier = false
                }
            )
        } else {
            BrigadierLoginContent(
                onLoginSuccess = {
                    isBrigadier = true
                }
            )
        }
    }
}

@Composable
private fun BrigadierLoginContent(onLoginSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var email by remember { mutableStateOf(BRIGADIER_EMAIL) }
    var password by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Бригадир (вход)",
            style = MaterialTheme.typography.titleMedium
        )
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Email") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(8.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Пароль") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(16.dp))

        if (isLoading) {
            CircularProgressIndicator()
        } else {
            Button(
                onClick = {
                    val cleanEmail = email.trim()
                    if (cleanEmail.isEmpty() || password.isEmpty()) {
                        Toast.makeText(context, "Введите email и пароль", Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    scope.launch {
                        isLoading = true
                        try {
                            val auth = FirebaseAuth.getInstance()
                            auth.signOut() // сбрасываем возможную анонимную сессию
                            auth.signInWithEmailAndPassword(cleanEmail, password).await()

                            if (auth.currentUser?.email.equals(BRIGADIER_EMAIL, ignoreCase = true)) {
                                onLoginSuccess()
                            } else {
                                auth.signOut()
                                Toast.makeText(context, "Нет прав бригадира", Toast.LENGTH_LONG).show()
                            }
                        } catch (e: Exception) {
                            Toast.makeText(
                                context,
                                "Ошибка входа: ${e.localizedMessage}",
                                Toast.LENGTH_LONG
                            ).show()
                        } finally {
                            isLoading = false
                        }
                    }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Войти")
            }
        }
    }
}

@Composable
private fun BrigadierAuthorizedContent(onLogout: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var changelog by remember { mutableStateOf("") }
    var isPublishing by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Бригадир: $BRIGADIER_EMAIL",
                style = MaterialTheme.typography.titleSmall
            )
            OutlinedButton(
                onClick = {
                    onLogout()
                    Toast.makeText(context, "Вы вышли из аккаунта", Toast.LENGTH_SHORT).show()
                }
            ) {
                Text("Выйти")
            }
        }

        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            value = changelog,
            onValueChange = { changelog = it },
            label = { Text("Что нового") },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 100.dp),
            maxLines = 6
        )

        Spacer(Modifier.height(12.dp))

        if (isPublishing) {
            CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally))
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = { changelog = "" }
                ) {
                    Text("Отмена")
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = {
                        val text = changelog.trim()
                        if (text.isEmpty() || text.length > 1000) {
                            Toast.makeText(
                                context,
                                "Текст должен быть от 1 до 1000 символов",
                                Toast.LENGTH_SHORT
                            ).show()
                            return@Button
                        }

                        scope.launch {
                            isPublishing = true
                            try {
                                val data = mapOf(
                                    "changelog" to text,
                                    "updatedAt" to System.currentTimeMillis()
                                )
                                FirebaseFirestore.getInstance()
                                    .collection("app_config")
                                    .document("update")
                                    .set(data, SetOptions.merge())
                                    .await()

                                changelog = ""
                                Toast.makeText(context, "Обновление опубликовано", Toast.LENGTH_SHORT).show()
                            } catch (e: Exception) {
                                Toast.makeText(
                                    context,
                                    "Ошибка: ${e.localizedMessage}",
                                    Toast.LENGTH_LONG
                                ).show()
                            } finally {
                                isPublishing = false
                            }
                        }
                    }
                ) {
                    Text("Опубликовать")
                }
            }
        }
    }
}