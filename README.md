# JARVIS Android — Gemma local como núcleo

## Princípios do projeto

- **Gemma local permanece como cérebro principal.** O fluxo de chat e o agente local chamam `GemmaLocalAIEngine`.
- Gemini Live é um modo remoto separado e opcional; não é fallback automático do Gemma.
- O agente só propõe ferramentas. A execução de alterações exige aprovação explícita na Central de Autorizações.
- Conteúdo de telas, notificações, arquivos e páginas é dado não confiável e não pode alterar as instruções do sistema.
- Senhas e campos marcados pelo Android como password são omitidos/redigidos e não podem ser preenchidos pelo agente.
- Memórias locais são cifradas com AES-GCM usando uma chave não exportável do Android Keystore.
- O JARVIS não solicita acesso amplo a arquivos; o modelo é importado pelo seletor de documentos do Android.

## Recursos nesta versão

- Gemma 2B via MediaPipe GenAI (arquivo de modelo importado pelo usuário).
- Inferência fora da thread principal, serializada para evitar chamadas concorrentes.
- Ciclo local de agente com limite de etapas.
- Ferramentas revisadas: ler tela, tocar, preencher campo, rolar, abrir aplicativo, abrir URL HTTPS, abrir discador sem chamar, criar lembrete, guardar memória e apagar memória.
- Serviço de Acessibilidade com limite de profundidade e nós, redação de campos de senha e revalidação do elemento.
- Autorizações de uso único com validade de 60 segundos.
- Lembretes locais inexactos via AlarmManager e notificações.
- Memória persistente Room cifrada.
- Google Agenda OAuth somente leitura (backend externo ainda precisa de auditoria).
- Voz Android / reconhecimento de fala com preferência offline; a disponibilidade offline depende do serviço de reconhecimento instalado.

## Importar o Gemma

1. Obtenha um arquivo compatível com MediaPipe GenAI e com o tipo de modelo configurado em `GemmaModelConfig`.
2. No JARVIS, abra **Permissões**.
3. Selecione **Importar arquivo Gemma (.bin)** e escolha o arquivo no seletor Android.
4. O arquivo é copiado para `filesDir/models/gemma/` e fica privado do aplicativo.
5. O primeiro uso carrega o modelo na memória. O desempenho depende da RAM, GPU e compatibilidade do aparelho.

A importação valida tamanho e gravação, mas ainda não valida uma assinatura/hash oficial do artefato. Use somente um modelo obtido de uma fonte confiável.

## Segurança e limites atuais

- O modelo não recebe ferramentas que enviem mensagens, façam chamadas, efetuem pagamentos ou alterem configurações sensíveis.
- Toque, preenchimento, rolagem, abertura de apps e criação de lembretes exigem aprovação individual.
- A aprovação expira em 60 segundos e é consumida uma única vez.
- O executor valida novamente o app/elemento visível antes de agir. Rolagem valida uma impressão SHA-256 da tela.
- O backend Gemini/Google Calendar não está incluído neste repositório; suas rotas, armazenamento, logs e controles precisam de auditoria separada.
- `SpeechRecognizer.EXTRA_PREFER_OFFLINE` é apenas uma preferência do Android, não garantia de reconhecimento 100% offline. O processamento de intenção continua no Gemma local.
- Previsão do tempo, leitura de notificações, captura de tela via MediaProjection, contatos, envio de SMS/e-mail, chamadas, pagamentos, rotinas avançadas e conectores externos permanecem TODOs/desativados até implementação e testes próprios.
- O serviço de Acessibilidade exige ativação manual em Configurações do Android e deve ser usado apenas com consentimento do proprietário do aparelho.

## Construir e testar

Requisitos: JDK 17, Android SDK instalado e licenças do SDK aceitas.

```bash
./gradlew :core:security:testDebugUnitTest :core:database:testDebugUnitTest :core:ai:testDebugUnitTest :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

O workflow `.github/workflows/build-apk.yml` executa testes e build no GitHub Actions. A compilação local nesta sessão não foi concluída porque o ambiente não conseguiu acessar `services.gradle.org` para baixar Gradle 8.9 e não tem Android SDK configurado.

## Comandos rápidos, rotinas e interrupção por voz
- A aba **Ações** permite criar comandos rápidos e rotinas locais.
- Os comandos e rotinas são armazenados com criptografia baseada no Android Keystore.
- Uma rotina contém até 10 etapas. Cada etapa precisa ser iniciada manualmente; o JARVIS
  não executa uma cadeia de ações sem supervisão.
- Qualquer ação que altere aplicativos ou o dispositivo continua exigindo aprovação
  individual na Central de Autorizações.
- Em **Voz**, a opção **Interrupção por voz (Barge-in)** mantém o reconhecimento da
  palavra "Jarvis" ativo durante a fala do TTS; diga "Jarvis" seguido do comando para reduzir falsos acionamentos por eco. A detecção interrompe a fala atual e
  encaminha o comando seguinte ao Gemma local. O comportamento depende do reconhecedor
  instalado no Android e precisa ser testado acusticamente no aparelho.
