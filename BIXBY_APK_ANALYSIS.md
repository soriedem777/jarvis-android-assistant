# Análise estática do APK Bixby Voice 4.1.21.2

## Escopo e limitações
Foi inspecionada a estrutura do APK, nomes de classes e bibliotecas nativas, assets e
configurações empacotadas. O aplicativo não foi instalado nem executado. Não foi feita
engenharia reversa completa do fluxo de execução. Portanto, os itens abaixo são
evidências de componentes presentes no pacote, não garantia de que todos funcionem
em qualquer aparelho Android.

## Componentes observados
- Componentes e bibliotecas relacionados a wake word / wake-up phrase.
- Reconhecimento de fala on-device Samsung e recursos de áudio/Voice Activity.
- TTS e reprodução de áudio.
- Quick Commands e Bixby Routines.
- Contexto de tela e integração profunda com apps/dispositivos Samsung.
- Modelos TensorFlow Lite e bibliotecas nativas específicas do ecossistema Samsung.

## Comparação com o JARVIS
O JARVIS já possui uma implementação inicial de detecção da palavra "Jarvis" por
`SpeechRecognizer`, motor TTS Android, captura de contexto por Acessibilidade e um
agente local baseado no Gemma. Assim, não se deve substituir essas peças por código
ou bibliotecas extraídas do Bixby.

## Melhorias recomendadas para fases futuras
1. Barge-in: interromper o TTS ao detectar fala do usuário, com gestão correta de foco
   de áudio e ciclo de vida do reconhecedor.
2. Wake word dedicada: avaliar futuramente um mecanismo local de baixa energia; o
   `SpeechRecognizer` contínuo não equivale ao detector especializado do Bixby.
3. Quick Commands: criar atalhos locais com intenções explícitas, catálogo fechado e
   autorização para ações que alterem apps ou dispositivo.
4. Rotinas: permitir sequências configuradas pelo usuário, com prévia, confirmação,
   limites e trilha de auditoria.
5. Conversa contínua: manter a sessão de voz aberta com estados claros e cancelamento
   imediato, sem permitir que o modelo execute ações sensíveis sem aprovação.

## Restrições de reutilização
O APK contém software, modelos, assets e bibliotecas proprietários da Samsung. Não
copiar, redistribuir, vincular ou empacotar esses binários/modelos/assets no JARVIS.
A implementação deve ser independente, usando APIs Android e componentes com licença
compatível. Recursos Samsung podem depender de firmware, serviços privilegiados,
conta/backend Samsung e hardware específico, não sendo portáveis diretamente.

## Decisão
Nenhum binário ou modelo do APK foi incorporado ao JARVIS. As ideias de produto foram
registradas para implementação independente após a validação do build e dos controles
de segurança existentes.
