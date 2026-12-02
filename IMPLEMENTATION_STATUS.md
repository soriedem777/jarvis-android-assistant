# JARVIS — status de implementação

## Núcleo preservado
- `GemmaLocalAIEngine` continua sendo a implementação principal de `AIEngine`.
- O chat e o agente local chamam Gemma; não há fallback automático para Gemini.
- Gemini Live permanece separado como modo remoto opcional.
- Voz local usa reconhecimento do Android com preferência offline e encaminha o texto reconhecido ao agente Gemma. A preferência offline do Android não garante que o provedor de reconhecimento seja totalmente local.

## Implementado nesta etapa
- Loop de agente local com limite de passos e catálogo fechado de ferramentas.
- Ferramentas: leitura textual da tela, toque, preenchimento, rolagem, abertura de app, lembrete local e gestão explícita de memória.
- Central de autorizações: aprovação individual, expiração em 60 segundos e consumo de uso único.
- Executor de ações separado do modelo.
- Revalidação do pacote e da identidade do elemento antes de tocar/preencher.
- Fingerprint SHA-256 da tela antes de rolar.
- Campos de senha redigidos e não elegíveis para preenchimento/toque.
- Captura de árvore de acessibilidade agrupada com debounce de 150 ms e limites de profundidade/nós.
- Memória persistente Room, com conteúdo cifrado por AES-GCM usando Android Keystore.
- Tela de memória para revisar, apagar itens e confirmar a exclusão total.
- Importação do modelo Gemma pelo seletor Android, para diretório privado do app, com limite de tamanho e substituição protegida do arquivo anterior.
- Inferência Gemma fora da thread principal e serializada; histórico, tela e memórias limitados ao orçamento aproximado do contexto configurado.
- Endpoint remoto restrito a HTTPS/WSS; token Live não fica mais na query string nem é impresso no Logcat. Sessões OAuth do Agenda ficam vinculadas ao servidor emissor e são descartadas localmente quando o endpoint muda.
- Backup Android desativado até existir política explícita de backup de dados.
- Workflow CI ampliado para executar testes de todos os módulos e compilar o APK.
- Gerador Python alterado para empacotar a árvore-fonte canônica sem apagá-la/recriá-la.

## Limites mantidos deliberadamente
- Previsão do tempo: TODO.
- Leitura de notificações, captura de tela MediaProjection, localização, mapas, contatos, leitura/escrita de SMS/e-mail, chamadas automáticas, pagamentos, rotinas recorrentes avançadas e conectores MCP: não ativados.
- Google Agenda continua somente leitura e depende de backend externo não incluído nesta entrega.
- Ações que alteram apps/dispositivo continuam exigindo aprovação; mensagens, dinheiro, segurança e exclusões não são executados automaticamente.
- O modelo Gemma importado é verificado por tamanho e gravação, não por assinatura/hash oficial do fornecedor. Importar somente arquivo de fonte confiável.

## Validação executada nesta sessão
- Compilação Kotlin isolada de `AuthorizationManager` e `ActionRiskClassifier`: passou.
- Smoke tests executáveis de expiração, uso único e classificação de risco: passaram.
- Compilação sintática isolada de `JarvisToolCall`, `JarvisToolRegistry`, `JarvisAgentCoordinator`, `GemmaLocalAIEngine` e `JarvisAccessibilityService` usando stubs de APIs Android/MediaPipe: passou.
- ZIP de projeto validado estruturalmente e arquivos essenciais conferidos.
- Build Android/Gradle completo e testes oficiais de módulos: **não executados**. O wrapper tentou baixar Gradle 8.9, mas a sessão não conseguiu resolver `services.gradle.org`; Android SDK também não está configurado aqui. O workflow GitHub Actions foi preparado para essa validação.

## Próxima fase de validação
1. Abrir o ZIP no Android Studio.
2. Executar `:core:security:testDebugUnitTest`, `:core:database:testDebugUnitTest`, `:core:ai:testDebugUnitTest` e `:app:testDebugUnitTest`.
3. Executar `:app:assembleDebug`.
4. Instalar em aparelho de teste e validar importação Gemma, chat local, voz local, acessibilidade, autorizações, lembretes e memória.
5. Só depois expandir ferramentas de comunicação, arquivos, localização e rotinas.

## Revisões após inspeção do APK Bixby
- Corrigido o truncamento fixo de 800 caracteres: o prompt de sistema completo do Gemma
  agora é preservado; os blocos opcionais de memória, tela e histórico consomem o
  orçamento restante com limites.
- Consolidado o CI no caminho reconhecido pelo GitHub (`.github/workflows/` na raiz).
  O workflow aninhado foi removido para evitar duplicidade/confusão.
- CI agora executa testes unitários explicitamente nos quatro módulos e gera APK Debug
  sem depender de segredos de assinatura.
- A análise estática do APK Bixby foi documentada em `BIXBY_APK_ANALYSIS.md`.
- Não foram incorporados binários, modelos, assets ou código proprietário da Samsung.
- Barge-in, wake word especializada de baixo consumo, Quick Commands configuráveis e
  rotinas continuam como melhorias futuras; não foram declaradas implementadas.

## Recursos inspirados no Bixby — implementação inicial
- Barge-in por palavra de ativação: durante a fala local do TTS, o reconhecimento de
  "Jarvis" pode permanecer ativo; ao detectar a palavra, a fala atual é interrompida e
  o texto subsequente segue para o agente Gemma local. Controle configurável na tela Voz.
- Central de comandos rápidos: atalhos criados pelo usuário são armazenados localmente
  com EncryptedSharedPreferences/Android Keystore e enviados ao Gemma quando acionados.
- Rotinas guiadas: até 10 instruções por rotina; cada etapa só é enviada ao Gemma após
  toque separado do usuário. Não há execução autônoma de sequência. Ações de dispositivo
  continuam sujeitas à Central de Autorizações.
- Limites: barge-in depende do serviço de reconhecimento de fala do Android e requer
  validação acústica no aparelho; a detecção por SpeechRecognizer não equivale a um
  detector dedicado de baixo consumo como o componente Samsung. Quick Commands e
  Rotinas são uma primeira versão local, sem gatilhos agendados ou execução em segundo plano.

## Validação das funcionalidades novas (2026-12-02)
- Verificação de sintaxe Kotlin dos arquivos alterados: sem erros de parser.
- Verificação de inferência/overload do novo repositório: sem diagnósticos nesses pontos.
- Compilação Gradle Android: tentada, mas bloqueada antes da configuração do projeto
  porque o ambiente não resolveu `services.gradle.org` ao baixar Gradle 8.9.
- Portanto, compilação real contra Android SDK/Compose e testes instrumentados ainda
  precisam ser executados pelo GitHub Actions ou Android Studio.
