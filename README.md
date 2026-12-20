# Trynnity

**Assistente de voz para Android, com IA na nuvem e modo offline.**

A Trynnity é uma assistente pessoal com identidade visual neon e uma guardiã androide como personagem. Ela conversa por voz e por texto, usa a sua própria chave de API quando há internet e continua funcionando com um modelo salvo no celular quando a conexão cai.

## O que a Trynnity faz

- **IA na nuvem com a sua chave:** OpenAI (GPT) ou Google (Gemini). A chave fica criptografada no Keystore do Android, só no seu celular.
- **Modo offline:** baixa um modelo de linguagem e roda direto no aparelho, sem internet.
- **Primeiro acesso com LGPD:** aceite explícito dos Termos de Uso e da Política de Privacidade, com versão e data registradas no celular.
- **Painel neon:** saudação, guardiã, ações rápidas e barra com o microfone no centro.
- **Acessibilidade:** tamanho de texto ajustável, compatível com TalkBack, botões grandes.
- **Excluir minha conta:** apaga todos os dados do app depois de confirmação digitada e da digital, rosto ou PIN do celular.

## Em desenvolvimento

- Modo Live com legenda e estados do microfone
- Rotinas ("sempre que…") e memória local
- Agenda, notícias, mapa de alertas e saúde do celular

## Baixar o APK de teste

Pelo celular, abra https://github.com/soriedem777/jarvis-android-assistant/releases/tag/trynnity-ultimo e toque em `trynnity-arm64.apk`.

Cada envio para o ramo `main` gera um APK novo automaticamente pelo GitHub Actions.

## Privacidade e segurança

- Nenhuma chave de API vai dentro do app ou do código. Cada pessoa usa a sua.
- O `.env` nunca vai para o GitHub (veja `.env.example`).
- Backup automático desligado: conversas e memória ficam só no celular.
- Não existe servidor da Trynnity.

## Licença

MIT, veja `LICENSE`. Os avisos de componentes de terceiros estão em `THIRD_PARTY_NOTICES.md`.
