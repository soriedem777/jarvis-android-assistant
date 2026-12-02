# JARVIS Android — arquitetura atualizada

## Núcleo de inteligência

`GemmaLocalAIEngine` continua sendo o único cérebro principal. A inferência ocorre fora da thread principal e é serializada por mutex. A API MediaPipe presente no projeto entrega a resposta completa; o fluxo atual não promete token streaming. O modo Gemini Live permanece como integração remota opcional, nunca como substituto automático do Gemma.

## Agente e ferramentas

`JarvisAgentCoordinator` implementa um ciclo limitado de até cinco etapas. `JarvisToolCall` aceita somente `read_screen`, `tap`, `type_text`, `scroll`, `open_app` e `set_reminder`. Leitura pode alimentar uma nova etapa do Gemma. Ações que alteram a tela são transformadas em pedidos pendentes; o modelo nunca chama diretamente o executor.

## Acessibilidade

`JarvisAccessibilityService` captura uma árvore textual limitada (profundidade 24, até 250 nós, texto limitado) e omite o conteúdo de campos de senha. Antes de tocar ou preencher, o executor exige o mesmo pacote, índice, texto, descrição, classe e limites de tela observados quando a ação foi proposta.

## Autorização

`AuthorizationManager` guarda pedidos por até 60 segundos e permite consumo de aprovação uma única vez. A aprovação é vinculada ao payload original; argumentos modificados não são aceitos. Recusa, expiração ou alvo alterado encerram a ação. Todas as ferramentas que alteram o dispositivo exigem aprovação, inclusive as de baixo risco.

## Memória

`MemoryRepository` liga os DAOs Room existentes a operações de consulta, gravação e exclusão; título e conteúdo são cifrados com AES-GCM e chave do Android Keystore. O agendamento de lembretes usa AlarmManager inexact e notificação local, sempre após aprovação. O contexto de memória e a tela são delimitados como dados não confiáveis no prompt do Gemma. O armazenamento ainda não é alimentado automaticamente pelo chat: isso evita gravar informações sem pedido explícito.

## Integrações e limites

Google Agenda continua no fluxo OAuth de leitura já existente. O backend não foi incluído nos arquivos recebidos, portanto não foi auditado. O WebSocket remoto agora envia token no cabeçalho `Authorization` e exige HTTPS/WSS; o backend precisa aceitar esse cabeçalho antes de o modo remoto ser considerado validado. A previsão do tempo, leitura de notificações, contatos, chamadas, SMS, rotinas recorrentes e conectores externos permanecem não implementados e não são simulados.
