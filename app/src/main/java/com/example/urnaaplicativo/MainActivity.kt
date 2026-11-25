package com.example.urnaaplicativo

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = AppDatabase.getDatabase(this)

        setContent {
            MaterialTheme {
                var telaAtual by remember { mutableStateOf("ADMIN") }
                var candidatosGlobais by remember { mutableStateOf<List<Candidato>>(emptyList()) }

                when (telaAtual) {
                    "ADMIN" -> TelaAdmin(
                        dao = db.candidatoDao(),
                        onIniciarVotacao = { listaAtual ->
                            candidatosGlobais = listaAtual
                            telaAtual = "VOTACAO"
                        }
                    )
                    "VOTACAO" -> TelaVotacao(
                        candidatos = candidatosGlobais,
                        votoDao = db.votoDao(),
                        onFinalizarVotacao = { telaAtual = "RESULTADO" },
                        onVoltar = { telaAtual = "ADMIN" }
                    )
                    "RESULTADO" -> TelaResultados(
                        candidatoDao = db.candidatoDao(),
                        votoDao = db.votoDao(),
                        onReiniciarVotacao = { telaAtual = "ADMIN" }
                    )
                }
            }
        }
    }
}

// ==========================================
// TELA DO ADMINISTRADOR
// ==========================================
@Composable
fun TelaAdmin(dao: CandidatoDao, onIniciarVotacao: (List<Candidato>) -> Unit) {
    val scope = rememberCoroutineScope()
    var listaCandidatos by remember { mutableStateOf<List<Candidato>>(emptyList()) }

    fun carregarCandidatos() {
        scope.launch {
            listaCandidatos = withContext(Dispatchers.IO) { dao.listarTodos() }
        }
    }

    LaunchedEffect(Unit) { carregarCandidatos() }

    var nome by remember { mutableStateOf("") }
    var numero by remember { mutableStateOf("") }
    var cargo by remember { mutableStateOf("") }
    var msg by remember { mutableStateOf("") }
    var isErro by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5)).padding(16.dp)) {
        Text("Cadastro de Candidatos", fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(value = nome, onValueChange = { nome = it }, label = { Text("Nome") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(
            value = numero, onValueChange = { if (it.length <= 2 && it.all { c -> c.isDigit() }) numero = it },
            label = { Text("Número (2 dígitos)") }, modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(8.dp))
        OutlinedTextField(value = cargo, onValueChange = { cargo = it }, label = { Text("Cargo") }, modifier = Modifier.fillMaxWidth())
        Spacer(modifier = Modifier.height(12.dp))

        Button(
            onClick = {
                if (nome.isBlank() || numero.isBlank() || cargo.isBlank()) {
                    msg = "Preencha todos os campos!"; isErro = true; return@Button
                }
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { dao.inserir(Candidato(0, nome, numero, cargo)) }
                        msg = "Candidato cadastrado!"; isErro = false
                        nome = ""; numero = ""; cargo = ""
                        carregarCandidatos()
                    } catch (e: Exception) {
                        msg = "Erro: O número $numero já está em uso!"; isErro = true
                    }
                }
            },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF81C784))
        ) { Text("CADASTRAR", fontSize = 16.sp, fontWeight = FontWeight.Bold) }

        Spacer(modifier = Modifier.height(8.dp))
        Button(
            onClick = { onIniciarVotacao(listaCandidatos) },
            modifier = Modifier.fillMaxWidth().height(50.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF1976D2))
        ) { Text("INICIAR VOTAÇÃO", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = Color.White) }

        if (msg.isNotEmpty()) {
            Text(msg, color = if (isErro) Color.Red else Color(0xFF1976D2), fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
        }

        Spacer(modifier = Modifier.height(16.dp))
        Text("Candidatos Cadastrados:", fontWeight = FontWeight.Bold, fontSize = 18.sp)

        LazyColumn(modifier = Modifier.fillMaxSize()) {
            items(listaCandidatos) { cand ->
                Card(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Row(modifier = Modifier.padding(12.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column {
                            Text(cand.nome, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(cand.cargo, fontSize = 14.sp, color = Color.Gray)
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(cand.numero, fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color(0xFF64B5F6))
                            Spacer(modifier = Modifier.width(8.dp))
                            IconButton(onClick = { scope.launch { withContext(Dispatchers.IO) { dao.deletar(cand.id) }; carregarCandidatos() } }) {
                                Icon(imageVector = Icons.Default.Delete, contentDescription = "Excluir", tint = Color.Red)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ==========================================
// TELA DE VOTAÇÃO (SEM CONTADOR VISÍVEL)
// ==========================================
@Composable
fun TelaVotacao(candidatos: List<Candidato>, votoDao: VotoDao, onFinalizarVotacao: () -> Unit, onVoltar: () -> Unit) {
    var numeroDigitado by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    var mostrarNotificacao by remember { mutableStateOf(false) }

    LaunchedEffect(mostrarNotificacao) {
        if (mostrarNotificacao) {
            delay(2000)
            mostrarNotificacao = false
        }
    }

    fun registrarVoto(candidatoId: Int?) {
        scope.launch {
            val dataHora = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
            withContext(Dispatchers.IO) { votoDao.inserir(Voto(0, candidatoId, dataHora)) }
            numeroDigitado = ""
            mostrarNotificacao = true // Apenas mostra a notificação verde
        }
    }

    fun tentarDigitarNumero(num: String) {
        if (numeroDigitado.length < 2) {
            numeroDigitado += num
        } else if (numeroDigitado.startsWith("99") && numeroDigitado.length < 4) {
            numeroDigitado += num
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier.fillMaxSize().background(Color(0xFFE8E8E8)).systemBarsPadding()
        ) {
            TextButton(onClick = onVoltar, modifier = Modifier.padding(8.dp)) {
                Text("⬅ Voltar a Cadastrar", color = Color.DarkGray, fontWeight = FontWeight.Bold)
            }

            Row(
                modifier = Modifier.weight(1f).padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // LADO ESQUERDO: LISTA
                Card(
                    modifier = Modifier.weight(0.5f).fillMaxHeight(),
                    colors = CardDefaults.cardColors(containerColor = Color.White)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Candidatos", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray)
                        Spacer(modifier = Modifier.height(12.dp))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(candidatos) { cand ->
                                Row(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Column {
                                        Text(cand.nome, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                        Text(cand.cargo, fontSize = 12.sp, color = Color.Gray)
                                    }
                                    Text(cand.numero, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1976D2))
                                }
                                Divider(color = Color.LightGray)
                            }
                        }
                    }
                }

                // LADO DIREITO: A MÁQUINA
                Column(
                    modifier = Modifier.weight(0.5f).fillMaxHeight().background(Color(0xFF2C323A), RoundedCornerShape(8.dp)).padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Visor (Apenas 2 quadrados)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Text("SEU VOTO PARA", fontSize = 14.sp, color = Color.LightGray, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            for (i in 0 until 2) {
                                Box(
                                    modifier = Modifier.size(50.dp).border(1.dp, Color.Gray, RoundedCornerShape(4.dp)).background(Color.White, RoundedCornerShape(4.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(numeroDigitado.getOrNull(i)?.toString() ?: "", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Teclado
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (linha in 0..2) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                for (coluna in 1..3) {
                                    val num = (linha * 3 + coluna).toString()
                                    BotaoTeclado(num, modifier = Modifier.weight(1f)) { tentarDigitarNumero(num) }
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Spacer(modifier = Modifier.weight(1f))
                            BotaoTeclado("0", modifier = Modifier.weight(1f)) { tentarDigitarNumero("0") }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Botões de Ação
                    Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        BotaoAcao("BRANCO", Color(0xFFF0F0F0), Color.Black, Modifier.fillMaxWidth()) { registrarVoto(null) }
                        BotaoAcao("CORRIGE", Color(0xFFE57373), Color.White, Modifier.fillMaxWidth()) { numeroDigitado = "" }
                        BotaoAcao("CONFIRMA", Color(0xFF4CAF50), Color.White, Modifier.fillMaxWidth()) {
                            if (numeroDigitado == "9999") {
                                onFinalizarVotacao()
                            } else if (numeroDigitado.length == 2) {
                                val candidatoEncontrado = candidatos.find { it.numero == numeroDigitado }
                                registrarVoto(candidatoEncontrado?.id)
                            }
                        }
                    }
                }
            }
            // O RODAPÉ COM OS CONTADORES FOI TOTALMENTE REMOVIDO DAQUI
        }

        // NOTIFICAÇÃO VERDE
        if (mostrarNotificacao) {
            Box(modifier = Modifier.align(Alignment.Center).background(Color(0xFF4CAF50), RoundedCornerShape(8.dp)).padding(horizontal = 32.dp, vertical = 16.dp)) {
                Text("Voto Confirmado!", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// ==========================================
// TELA DE RESULTADOS (DASHBOARD)
// ==========================================
data class ResultadoCandidato(val candidato: Candidato, val votos: Int, val porcentagem: Float)

@Composable
fun TelaResultados(candidatoDao: CandidatoDao, votoDao: VotoDao, onReiniciarVotacao: () -> Unit) {
    val scope = rememberCoroutineScope()
    var carregando by remember { mutableStateOf(true) }
    var resultados by remember { mutableStateOf<List<ResultadoCandidato>>(emptyList()) }
    var brancos by remember { mutableStateOf(0) }
    var totalValidos by remember { mutableStateOf(0) }

    fun carregarResultados() {
        scope.launch {
            carregando = true
            withContext(Dispatchers.IO) {
                val candidatos = candidatoDao.listarTodos()
                val vBrancos = votoDao.contarVotosBrancos()
                var vValidos = 0
                val tempResultados = mutableListOf<ResultadoCandidato>()

                for (cand in candidatos) {
                    val votosCand = votoDao.contarVotosPorCandidato(cand.id)
                    vValidos += votosCand
                    tempResultados.add(ResultadoCandidato(cand, votosCand, 0f))
                }

                val finalResultados = tempResultados.map { res ->
                    val porc = if (vValidos > 0) (res.votos.toFloat() / vValidos.toFloat()) * 100f else 0f
                    res.copy(porcentagem = porc)
                }.sortedByDescending { it.votos }

                withContext(Dispatchers.Main) {
                    resultados = finalResultados
                    brancos = vBrancos
                    totalValidos = vValidos
                    carregando = false
                }
            }
        }
    }

    LaunchedEffect(Unit) { carregarResultados() }

    if (carregando) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    val vencedor = if (resultados.isNotEmpty() && resultados[0].votos > 0) resultados[0] else null

    Column(modifier = Modifier.fillMaxSize().background(Color(0xFFF5F5F5)).systemBarsPadding().padding(24.dp)) {
        Text("Resultado da Eleição", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.DarkGray, modifier = Modifier.fillMaxWidth(), textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(24.dp))

        // CARD DO VENCEDOR
        if (vencedor != null) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF81C784)),
                elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
            ) {
                Column(modifier = Modifier.padding(24.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("🏆 VENCEDOR", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(vencedor.candidato.nome, fontSize = 32.sp, color = Color.White, fontWeight = FontWeight.Bold)
                    Text("${vencedor.candidato.cargo} | Número: ${vencedor.candidato.numero}", fontSize = 16.sp, color = Color.White)
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("${String.format("%.1f", vencedor.porcentagem)}% dos votos válidos", fontSize = 18.sp, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        } else {
            Card(modifier = Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color.LightGray)) {
                Text("Nenhum voto registrado.", modifier = Modifier.padding(24.dp).fillMaxWidth(), textAlign = TextAlign.Center, fontWeight = FontWeight.Bold)
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        Text("Apuração Detalhada:", fontSize = 20.sp, fontWeight = FontWeight.Bold)

        // LISTA DE CANDIDATOS COM PORCENTAGEM
        LazyColumn(modifier = Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(resultados) { res ->
                Card(colors = CardDefaults.cardColors(containerColor = Color.White)) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(res.candidato.nome, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text("${res.votos} votos", fontWeight = FontWeight.Bold, color = Color.DarkGray)
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { res.porcentagem / 100f },
                            modifier = Modifier.fillMaxWidth().height(8.dp),
                            color = Color(0xFF64B5F6),
                            trackColor = Color(0xFFE0E0E0)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text("${String.format("%.1f", res.porcentagem)}%", fontSize = 12.sp, color = Color.Gray)
                    }
                }
            }
        }

        // RESUMO DE VOTOS NULOS/BRANCOS
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFFFCDD2)), modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
            Row(modifier = Modifier.padding(16.dp).fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Votos Nulos / Brancos", fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
                Text("$brancos", fontWeight = FontWeight.Bold, color = Color(0xFFC62828))
            }
        }

        // BOTÃO DE REINICIAR
        Button(
            onClick = {
                scope.launch {
                    withContext(Dispatchers.IO) { votoDao.limparTodosOsVotos() }
                    onReiniciarVotacao()
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE57373))
        ) {
            Text("🔄 REINICIAR VOTAÇÃO", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

// COMPONENTES REUTILIZÁVEIS
@Composable
fun BotaoTeclado(texto: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.aspectRatio(1f),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF3B424D)),
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(texto, fontSize = 20.sp, color = Color.White)
    }
}

@Composable
fun BotaoAcao(texto: String, corFundo: Color, corTexto: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = modifier.height(52.dp),
        colors = ButtonDefaults.buttonColors(containerColor = corFundo),
        shape = RoundedCornerShape(6.dp),
        contentPadding = PaddingValues(0.dp)
    ) {
        Text(texto, fontSize = 14.sp, color = corTexto, fontWeight = FontWeight.Bold)
    }
}