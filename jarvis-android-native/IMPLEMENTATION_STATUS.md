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
