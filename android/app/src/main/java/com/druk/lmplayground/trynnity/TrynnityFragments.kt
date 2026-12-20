package com.druk.lmplayground.trynnity

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.widget.Toast
import androidx.compose.ui.platform.ComposeView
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
                    aoConversar = { findNavController().navigate(R.id.nav_home) },
                    aoModelos = { findNavController().navigate(R.id.nav_models) },
                    aoConfiguracoes = { findNavController().navigate(R.id.nav_settings) },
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
