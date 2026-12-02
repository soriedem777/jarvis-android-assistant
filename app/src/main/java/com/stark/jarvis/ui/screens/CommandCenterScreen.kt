package com.stark.jarvis.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.stark.jarvis.agent.JarvisCommandRepository
import com.stark.jarvis.agent.JarvisQuickCommand
import com.stark.jarvis.agent.JarvisRoutine
import com.stark.jarvis.ui.theme.JarvisCyan
import com.stark.jarvis.ui.theme.JarvisDarkBg
import com.stark.jarvis.ui.theme.JarvisSurface
import kotlinx.coroutines.launch

@Composable
fun CommandCenterScreen(
    repository: JarvisCommandRepository,
    onRunPrompt: suspend (String) -> String
) {
    val scope = rememberCoroutineScope()
    var commands by remember { mutableStateOf(repository.quickCommands()) }
    var routines by remember { mutableStateOf(repository.routines()) }
    var commandTitle by remember { mutableStateOf("") }
    var commandPrompt by remember { mutableStateOf("") }
    var routineTitle by remember { mutableStateOf("") }
    var routineStepsText by remember { mutableStateOf("") }
    var resultText by remember { mutableStateOf("") }
    var isBusy by remember { mutableStateOf(false) }
    var activeRoutineId by remember { mutableStateOf<String?>(null) }
    var activeStepIndex by remember { mutableStateOf(0) }

    fun refresh() {
        commands = repository.quickCommands()
        routines = repository.routines()
    }

    fun runPrompt(prompt: String) {
        if (isBusy) return
        scope.launch {
            isBusy = true
            resultText = "Enviando instrução ao Gemma local…"
            resultText = runCatching { onRunPrompt(prompt) }
                .getOrElse { "Falha ao processar a instrução: ${it.message ?: "erro desconhecido"}" }
            isBusy = false
        }
    }

    fun runRoutineStep(routine: JarvisRoutine, index: Int) {
        val step = routine.steps.getOrNull(index) ?: return
        activeRoutineId = routine.id
        activeStepIndex = index
        runPrompt(step)
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("CENTRAL DE COMANDOS", color = JarvisCyan, fontSize = 13.sp)
        Text(
            "Atalhos e rotinas são enviados ao Gemma local. Ações que alteram aplicativos ou o aparelho continuam dependendo da Central de Autorizações.",
            color = Color.LightGray,
            fontSize = 11.sp
        )

        Card(colors = CardDefaults.cardColors(containerColor = JarvisSurface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NOVO COMANDO RÁPIDO", color = JarvisCyan)
                OutlinedTextField(
                    value = commandTitle,
                    onValueChange = { commandTitle = it.take(40) },
                    label = { Text("Nome do atalho") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = commandPrompt,
                    onValueChange = { commandPrompt = it.take(500) },
                    label = { Text("Instrução para o Gemma") },
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        if (repository.addQuickCommand(commandTitle, commandPrompt)) {
                            commandTitle = ""
                            commandPrompt = ""
                            refresh()
                            resultText = "Comando rápido salvo localmente e protegido por criptografia."
                        } else {
                            resultText = "Não foi possível salvar. Verifique os campos, nomes duplicados e o limite de atalhos."
                        }
                    },
                    enabled = commandTitle.isNotBlank() && commandPrompt.isNotBlank() && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                ) { Text("Salvar comando", color = JarvisDarkBg) }
            }
        }

        Text("COMANDOS SALVOS (${commands.size})", color = JarvisCyan, fontSize = 12.sp)
        if (commands.isEmpty()) {
            Text("Nenhum atalho cadastrado.", color = Color.Gray, fontSize = 11.sp)
        }
        commands.forEach { command: JarvisQuickCommand ->
            Card(colors = CardDefaults.cardColors(containerColor = JarvisSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(command.title, color = Color.White)
                    Text(command.prompt, color = Color.LightGray, fontSize = 11.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { runPrompt(command.prompt) }, enabled = !isBusy) {
                            Text("Executar")
                        }
                        OutlinedButton(onClick = {
                            repository.removeQuickCommand(command.id)
                            refresh()
                        }, enabled = !isBusy) { Text("Excluir") }
                    }
                }
            }
        }

        Card(colors = CardDefaults.cardColors(containerColor = JarvisSurface), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("NOVA ROTINA", color = JarvisCyan)
                OutlinedTextField(
                    value = routineTitle,
                    onValueChange = { routineTitle = it.take(40) },
                    label = { Text("Nome da rotina") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = routineStepsText,
                    onValueChange = { routineStepsText = it.take(5000) },
                    label = { Text("Etapas (uma instrução por linha, até 10)") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                Button(
                    onClick = {
                        val steps = routineStepsText.lines().map { it.trim() }.filter { it.isNotBlank() }
                        if (repository.addRoutine(routineTitle, steps)) {
                            routineTitle = ""
                            routineStepsText = ""
                            refresh()
                            resultText = "Rotina salva. Cada etapa será executada separadamente."
                        } else {
                            resultText = "Não foi possível salvar. Informe um nome e pelo menos uma etapa; nomes duplicados não são permitidos."
                        }
                    },
                    enabled = routineTitle.isNotBlank() && routineStepsText.isNotBlank() && !isBusy,
                    colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan)
                ) { Text("Salvar rotina", color = JarvisDarkBg) }
            }
        }

        Text("ROTINAS SALVAS (${routines.size})", color = JarvisCyan, fontSize = 12.sp)
        if (routines.isEmpty()) {
            Text("Nenhuma rotina cadastrada.", color = Color.Gray, fontSize = 11.sp)
        }
        routines.forEach { routine: JarvisRoutine ->
            Card(colors = CardDefaults.cardColors(containerColor = JarvisSurface), modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(routine.title, color = Color.White)
                    routine.steps.forEachIndexed { index, step ->
                        Text("${index + 1}. $step", color = Color.LightGray, fontSize = 11.sp)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { runRoutineStep(routine, 0) },
                            enabled = !isBusy
                        ) { Text("Iniciar") }
                        val isActive = activeRoutineId == routine.id
                        val nextIndex = if (isActive) activeStepIndex + 1 else 1
                        OutlinedButton(
                            onClick = { runRoutineStep(routine, nextIndex) },
                            enabled = !isBusy && isActive && nextIndex < routine.steps.size
                        ) { Text("Próxima etapa") }
                        OutlinedButton(
                            onClick = {
                                repository.removeRoutine(routine.id)
                                if (activeRoutineId == routine.id) activeRoutineId = null
                                refresh()
                            },
                            enabled = !isBusy
                        ) { Text("Excluir") }
                    }
                    if (activeRoutineId == routine.id) {
                        Text(
                            "Etapa ${activeStepIndex + 1} de ${routine.steps.size}. Avance manualmente somente depois de revisar o resultado e resolver qualquer autorização pendente.",
                            color = JarvisCyan,
                            fontSize = 10.sp
                        )
                    }
                }
            }
        }

        if (resultText.isNotBlank()) {
            Card(colors = CardDefaults.cardColors(containerColor = JarvisSurface), modifier = Modifier.fillMaxWidth()) {
                Text(resultText, color = Color.White, modifier = Modifier.padding(12.dp), fontSize = 12.sp)
            }
        }
        if (isBusy) {
            Text("Gemma está processando…", color = JarvisCyan, fontSize = 11.sp)
        }
        Spacer(Modifier.height(12.dp))
    }
}
