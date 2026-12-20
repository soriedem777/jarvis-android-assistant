package com.druk.lmplayground.trynnity

import android.app.Activity
import android.app.ActivityManager
import android.app.KeyguardManager
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.ui.platform.ComposeView
import androidx.work.WorkManager
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.druk.lmplayground.R
import com.druk.lmplayground.theme.PlaygroundTheme

/** Painel principal. Se os termos ainda não foram aceitos, manda para o Primeiro acesso. */
class PainelFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                PainelScreen(
                    nome = TrynnityPrefs.nome(requireContext()),
                    aoConversar = { findNavController().navigate(R.id.nav_conversa) },
                    aoModoLive = { findNavController().navigate(R.id.nav_live) },
                    aoModelos = { findNavController().navigate(R.id.nav_models) },
                    aoConfiguracoes = { findNavController().navigate(R.id.nav_config) },
                    aoMapa = { findNavController().navigate(R.id.nav_mapa) },
                    aoNoticias = { findNavController().navigate(R.id.nav_noticias) },
                    aoRotinas = { findNavController().navigate(R.id.nav_rotinas) },
                    aoAgenda = { findNavController().navigate(R.id.nav_agenda) },
                    aoEmBreve = { nome ->
                        Toast.makeText(requireContext(), "$nome chega numa próxima versão.", Toast.LENGTH_SHORT).show()
                    },
                )
            }
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        if (!TrynnityPrefs.aceitouTermos(requireContext())) {
            findNavController().navigate(R.id.action_painel_to_primeiro_acesso)
        }
    }

    /** Rotina pedida pela notificação, ou a da primeira abertura do dia. */
    override fun onResume() {
        super.onResume()
        val ctx = requireContext()
        if (!TrynnityPrefs.aceitouTermos(ctx)) return
        val pedida = Rotinas.pendente
        val id = if (pedida > 0) {
            Rotinas.pendente = 0
            pedida
        } else {
            Rotinas.paraPrimeiraAbertura(ctx)?.also { Rotinas.marcarExecutada(ctx, it) }?.id ?: 0L
        }
        if (id > 0) findNavController().navigate(R.id.nav_live, Bundle().apply { putLong(ModoLiveFragment.ARG_ROTINA, id) })
    }
}

/** Primeiro acesso com o aceite da LGPD. */
class PrimeiroAcessoFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                OnboardingScreen(
                    aoAbrirTermos = {
                        findNavController().navigate(R.id.nav_documento, bundleOf(DocumentoFragment.ARG to DocumentoLegal.TERMOS.name))
                    },
                    aoAbrirPrivacidade = {
                        findNavController().navigate(R.id.nav_documento, bundleOf(DocumentoFragment.ARG to DocumentoLegal.PRIVACIDADE.name))
                    },
                    aoComecar = { nome ->
                        TrynnityPrefs.registrarAceite(requireContext(), nome)
                        findNavController().navigate(R.id.action_primeiro_acesso_to_painel)
                    },
                )
            }
        }
    }
}

/** Termos de Uso ou Política de Privacidade. */
class DocumentoFragment : Fragment() {

    companion object {
        const val ARG = "documento"
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        val documento = runCatching {
            DocumentoLegal.valueOf(arguments?.getString(ARG) ?: DocumentoLegal.TERMOS.name)
        }.getOrDefault(DocumentoLegal.TERMOS)
        setContent {
            PlaygroundTheme {
                DocumentoScreen(documento = documento, aoVoltar = { findNavController().popBackStack() })
            }
        }
    }
}

/** Configurações do Trynnity, incluindo "Excluir minha conta". */
class ConfigFragment : Fragment() {

    private val confirmarIdentidade = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode == Activity.RESULT_OK) {
            apagarTudo()
        } else {
            Toast.makeText(requireContext(), "Exclusão cancelada.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                ConfigScreen(
                    aoVoltar = { findNavController().popBackStack() },
                    aoModelos = { findNavController().navigate(R.id.nav_models) },
                    aoAvancado = { findNavController().navigate(R.id.nav_settings) },
                    aoTermos = {
                        findNavController().navigate(R.id.nav_documento, bundleOf(DocumentoFragment.ARG to DocumentoLegal.TERMOS.name))
                    },
                    aoPrivacidade = {
                        findNavController().navigate(R.id.nav_documento, bundleOf(DocumentoFragment.ARG to DocumentoLegal.PRIVACIDADE.name))
                    },
                    aoExcluirTudo = { pedirConfirmacaoDoCelular() },
                )
            }
        }
    }

    /** Segurança extra: pede digital, rosto ou PIN do celular antes de apagar. */
    @Suppress("DEPRECATION")
    private fun pedirConfirmacaoDoCelular() {
        val keyguard = requireContext().getSystemService(KeyguardManager::class.java)
        val intent = keyguard?.createConfirmDeviceCredentialIntent(
            "Excluir minha conta",
            "Confirme que é você para apagar todos os dados da Trynnity",
        )
        if (keyguard != null && keyguard.isDeviceSecure && intent != null) {
            confirmarIdentidade.launch(intent)
        } else {
            // Celular sem bloqueio de tela: a confirmação digitada (EXCLUIR) já foi feita.
            apagarTudo()
        }
    }

    /**
     * Apaga tudo o que a Trynnity guardou neste celular:
     * 1) cancela tarefas agendadas; 2) destrói a chave mestra do Keystore;
     * 3) limpa todos os dados do app (banco, preferências, arquivos, cache).
     * O Android fecha o app ao terminar; na próxima abertura aparece o Primeiro acesso.
     */
    private fun apagarTudo() {
        val ctx = requireContext().applicationContext
        runCatching { WorkManager.getInstance(ctx).cancelAllWork() }
        CofreChave.destruirChaveMestra()
        TrynnityConfig.esquecer()
        Toast.makeText(ctx, "Apagando seus dados…", Toast.LENGTH_SHORT).show()
        val ok = ctx.getSystemService(ActivityManager::class.java)?.clearApplicationUserData() ?: false
        if (!ok) {
            Toast.makeText(ctx, "Não foi possível apagar tudo. Tente de novo.", Toast.LENGTH_LONG).show()
        }
    }
}

/** Conversa por texto com a nuvem e troca automática de provedor. */
class ConversaFragment : Fragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                ConversaScreen(
                    aoVoltar = { findNavController().popBackStack() },
                    aoAbrirOffline = { abrirOffline() },
                    aoConfigurar = { findNavController().navigate(R.id.nav_config) },
                )
            }
        }
    }

    /** Leva às Configurações para ligar um provedor ou escolher o modelo local. */
    private fun abrirOffline() {
        findNavController().navigate(R.id.nav_config)
    }
}

/** Modo Live: conversa por voz. */
class ModoLiveFragment : Fragment() {
    companion object { const val ARG_ROTINA = "rotina" }

    private var rotina = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Lê uma vez só: ao girar a tela a rotina não é repetida.
        rotina = arguments?.getLong(ARG_ROTINA, 0L) ?: 0L
        arguments?.remove(ARG_ROTINA)
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                ModoLiveScreen(
                    aoVoltar = { findNavController().popBackStack() },
                    aoTeclado = { findNavController().navigate(R.id.nav_conversa) },
                    aoAbrirOffline = { findNavController().navigate(R.id.nav_config) },
                    rotinaId = rotina.also { rotina = 0L },
                )
            }
        }
    }
}

/** Mapa de alertas: terremotos, tempestades e o tempo da sua região. */
class MapaFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme { MapaScreen(aoVoltar = { findNavController().popBackStack() }) }
        }
    }
}

/** Notícias: Google Notícias e os sites escolhidos pelo usuário. */
class NoticiasFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                NoticiasScreen(
                    aoVoltar = { findNavController().popBackStack() },
                    aoModoLive = { findNavController().navigate(R.id.nav_live) },
                    aoMais = { findNavController().navigate(R.id.nav_config) },
                    aoEmBreve = { findNavController().navigate(R.id.nav_rotinas) },
                )
            }
        }
    }
}

/** Agenda do celular. */
class AgendaFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                AgendaScreen(
                    aoVoltar = { findNavController().popBackStack() },
                    aoModoLive = { findNavController().navigate(R.id.nav_live) },
                )
            }
        }
    }
}

/** Rotinas ("sempre que eu acordar…"). */
class RotinasFragment : Fragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View = ComposeView(inflater.context).apply {
        layoutParams = LayoutParams(MATCH_PARENT, MATCH_PARENT)
        setContent {
            PlaygroundTheme {
                RotinasScreen(
                    aoVoltar = { findNavController().popBackStack() },
                    aoExecutar = { id ->
                        findNavController().navigate(R.id.nav_live, Bundle().apply { putLong(ModoLiveFragment.ARG_ROTINA, id) })
                    },
                    aoModoLive = { findNavController().navigate(R.id.nav_live) },
                    aoNoticias = { findNavController().navigate(R.id.nav_noticias) },
                    aoMais = { findNavController().navigate(R.id.nav_config) },
                )
            }
        }
    }
}
