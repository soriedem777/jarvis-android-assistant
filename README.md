# Trynnity

Assistente de voz para Android, com IA na nuvem (usando a chave de API de cada pessoa) e modelo local offline quando não há internet.

## Como baixar o APK de teste

1. Pelo celular, abra https://github.com/soriedem777/jarvis-android-assistant/releases/tag/trynnity-ultimo e toque em `trynnity-arm64.apk`.

Ou, pela aba **Actions**:
2. Toque na execução mais recente de **Gerar APK do Trynnity** que estiver verde.
3. Em **Artifacts**, baixe **Trynnity-apk**, descompacte e instale o `.apk`.

## Segurança

- Nenhuma chave de API vai dentro do app. Cada pessoa cola a sua nas Configurações e ela fica criptografada no Keystore do Android.
- O `.env` nunca vai para o GitHub (veja `.env.example`).
- Backup automático desligado: conversas e memória ficam só no celular.

## Créditos

Baseado no [LM Playground](https://github.com/andriydruk/LMPlayground) de Andriy Druk (licença MIT, veja `LICENSE`), via o projeto Hórus. Usa o [llama.cpp](https://github.com/ggml-org/llama.cpp).
