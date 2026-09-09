package com.ruptr.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import kotlin.random.Random

@Composable
fun FrictionFlowScreen(
    onSuccess: () -> Unit,
    onCancel: () -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    val totalSteps = 3
    var num1 by remember { mutableIntStateOf(generateNum(step)) }
    var num2 by remember { mutableIntStateOf(generateNum(step)) }
    var answer by remember { mutableStateOf("") }
    var hasError by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("Wait a moment", style = MaterialTheme.typography.headlineMedium)
        Spacer(modifier = Modifier.height(16.dp))
        Text("Before disabling protection, please solve this problem:")
        Spacer(modifier = Modifier.height(32.dp))

        Text(
            text = "$num1 x $num2 =",
            style = MaterialTheme.typography.headlineLarge
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = answer,
            onValueChange = {
                answer = it
                hasError = false
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            isError = hasError,
            singleLine = true
        )

        Spacer(modifier = Modifier.height(32.dp))

        Row {
            TextButton(onClick = onCancel) {
                Text("Cancel")
            }
            Spacer(modifier = Modifier.weight(1f))
            Button(
                onClick = {
                    val correct = num1 * num2
                    if (answer.toIntOrNull() == correct) {
                        if (step < totalSteps - 1) {
                            step++
                            num1 = generateNum(step)
                            num2 = generateNum(step)
                            answer = ""
                        } else {
                            onSuccess()
                        }
                    } else {
                        hasError = true
                    }
                }
            ) {
                Text("Submit")
            }
        }
    }
}

private fun generateNum(step: Int): Int {
    return when (step) {
        0 -> Random.nextInt(3, 10)
        1 -> Random.nextInt(6, 13)
        else -> Random.nextInt(11, 20)
    }
}
