package com.druk.lmplayground.trynnity

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

enum class DocumentoLegal { TERMOS, PRIVACIDADE }

private data class Secao(val titulo: String, val texto: String)

@Composable
fun DocumentoScreen(documento: DocumentoLegal, aoVoltar: () -> Unit) {
    val (titulo, intro, secoes) = when (documento) {
        DocumentoLegal.TERMOS -> Triple(
            "Termos de Uso",
            "Ao usar a Trynnity, você concorda com estes termos.",
            listOf(
                Secao("O que é a Trynnity", "Uma assistente de voz que roda no celular, com IA na nuvem (usando a sua chave ou conta) ou com um modelo local offline."),
                Secao("Sua chave de API", "Você é responsável pela sua chave e pelos custos cobrados pelo provedor escolhido (Google, Groq, OpenRouter, Anthropic ou OpenAI). A Trynnity não cobra pelo uso."),
                Secao("Uso permitido", "[DEFINIR — ex.: proibido usar para atividades ilegais ou para prejudicar outras pessoas]."),
                Secao("Limites da IA", "A IA pode errar. Confira informações importantes, principalmente de saúde, dinheiro e leis."),
                Secao("Permissões do celular", "O app só acessa agenda, contatos e outras áreas com a sua autorização, que pode ser retirada a qualquer momento."),
                Secao("Alterações", "Estes termos podem mudar, e avisaremos no app."),
                Secao("Contato e foro", "[E-MAIL DE CONTATO] · Foro da comarca de [CIDADE/UF]."),
            ),
        )
        DocumentoLegal.PRIVACIDADE -> Triple(
            "Política de Privacidade",
            "Esta política explica quais dados pessoais a Trynnity trata, por quê e quais são os seus direitos pela Lei Geral de Proteção de Dados (Lei 13.709/2018).",
            listOf(
                Secao("Quem é o controlador", "[NOME OU EMPRESA RESPONSÁVEL], [CPF/CNPJ], [ENDEREÇO]. Encarregado de dados: [NOME] · [E-MAIL DE CONTATO]."),
                Secao("Dados tratados", "Nome ou apelido, comandos de voz e texto, memória e rotinas, e, com sua permissão: agenda, contatos, notificações, localização e arquivos que você pedir."),
                Secao("Para que usamos", "Entender e responder seus pedidos, executar rotinas, mostrar alertas da sua região e gerar os relatórios do celular."),
                Secao("Base legal", "[CONSENTIMENTO / EXECUÇÃO DO SERVIÇO — DEFINIR COM ADVOGADO]."),
                Secao("Onde ficam os dados", "Conversas, memória, rotinas e a chave de API ficam guardadas só neste celular. Não há servidor da Trynnity."),
                Secao("Compartilhamento", "Quando você usa a IA na nuvem, o texto do pedido é enviado ao provedor escolhido (Google, Groq, OpenRouter, Anthropic ou OpenAI), que segue a política dele. Com o modelo local, nada sai do celular. Para o mapa e o tempo, a localização aproximada é enviada à Open-Meteo; terremotos (USGS), tempestades (NASA) e notícias (Google Notícias e os sites que você adicionar) são só baixados, sem enviar dados seus."),
                Secao("Por quanto tempo", "Até você apagar no app ou desinstalar. [DEFINIR SE HÁ OUTRO PRAZO]."),
                Secao("Seus direitos", "Confirmar o tratamento, acessar, corrigir, apagar, levar seus dados para outro serviço e retirar o consentimento, nas Configurações ou pelo contato do item 1."),
                Secao("Segurança", "Dados guardados na área privada do app, sem backup automático na nuvem."),
                Secao("Mudanças nesta política", "Avisaremos no app antes de qualquer mudança importante."),
            ),
        )
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(TCores.Fundo)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = aoVoltar) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar", tint = TCores.Ciano)
            }
            Text(
                titulo.uppercase(), style = EstiloTitulo, fontSize = 17.sp, color = TCores.Branco,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(
            "Modelo para preencher. Revise com um advogado antes de publicar.",
            color = TCores.Amarelo, fontSize = 13.sp,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, TCores.Amarelo.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(12.dp),
        )
        Text(intro, color = TCores.Branco.copy(alpha = 0.85f), fontSize = 14.sp, lineHeight = 20.sp)
        Text("Última atualização: [DATA]", color = TCores.Cinza, fontSize = 12.sp)
        secoes.forEachIndexed { i, s ->
            HorizontalDivider(color = TCores.Cinza.copy(alpha = 0.2f))
            Text(
                "${i + 1}. ${s.titulo}", color = TCores.Branco, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier.semantics { heading() },
            )
            Text(s.texto, color = TCores.CinzaClaro, fontSize = 14.sp, lineHeight = 20.sp)
        }
    }
}
