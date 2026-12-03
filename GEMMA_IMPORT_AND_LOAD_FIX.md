# JARVIS — consolidação da importação e inicialização do Gemma

## Base e integrações aplicadas

Base: `JARVIS-com-bargein-comandos-rotinas(1).zip`.

Integrações incorporadas:
- Patch CPU/OpenCL: MediaPipe GenAI 0.10.21, backend CPU explícito, diagnóstico do arquivo e botão para testar o carregamento.
- Patch de segurança REV1: política de proteção de dados, validação do coordenador/acessibilidade, migração segura de memória e testes correspondentes.
- Patch de voz local revisado: preferência pelo reconhecedor on-device quando suportado, com fallback de compatibilidade documentado.

## Correções adicionais nesta consolidação

1. O destino do modelo é sempre derivado de `context.filesDir/models/gemma/<nome-configurado>`; o caminho canônico é verificado para permanecer dentro do armazenamento privado do aplicativo.
2. A importação verifica se o diretório privado existe e permite gravação antes de copiar.
3. O tamanho anunciado pelo provedor SAF é comparado com o número real de bytes copiados quando essa informação está disponível.
4. A cópia é feita para `.importing`, com buffer de 1 MiB e `fsync`; somente depois de validar tamanho é promovida ao nome definitivo.
5. O modelo anterior é preservado temporariamente e restaurado se a promoção falhar.
6. A gravação final é verificada novamente por tipo de arquivo e tamanho.
7. O diagnóstico da Central de Permissões mostra o caminho exato, existência do diretório/arquivo, permissão de gravação, tamanho final, temporário, backup e estado de carregamento em RAM.
8. A tela atualiza o diagnóstico ao abrir/retomar, após importar e após testar o carregamento.
9. O botão de teste distingue importação concluída de inicialização real do MediaPipe. A importação não é apresentada como prova de que o modelo carregou.
10. O carregamento fica bloqueado enquanto uma importação está em andamento.

## Diagnóstico importante

O APK `JARVIS-Debug-APK(1).zip` enviado em 02/12 já contém símbolos de `importModel`, o botão `Testar carregamento do Gemma` e a indicação do backend CPU. Portanto, a mensagem de arquivo ausente, isoladamente, não prova que o APK não tenha importador. Ela pode indicar que a importação não foi concluída, que o modelo não foi copiado para o sandbox desse pacote instalado, ou que o dispositivo está executando outro build/pacote. O novo diagnóstico foi acrescentado para separar esses casos sem adivinhação.

## Limitações de validação

- A compilação não foi concluída neste ambiente: o Gradle Wrapper tentou obter Gradle 8.9 e a rede estava indisponível (`UnknownHostException: services.gradle.org`).
- Não foi possível executar o APK em um dispositivo Android nesta sessão.
- O backend CPU evita a inicialização OpenCL que falhou no aparelho, mas não garante compatibilidade do artefato `.bin`: um modelo quantizado/convertido especificamente para GPU pode não ser aceito pela CPU.
- Antes de publicar, executar `./gradlew :app:testDebugUnitTest :app:assembleDebug` e revisar `git diff --check` no Android/CI.

## Próximo teste no aparelho

1. Instalar o APK construído a partir deste código consolidado.
2. Abrir Central de Permissões e observar o caminho mostrado.
3. Importar o arquivo `.bin` original.
4. Confirmar a mensagem `IMPORTAÇÃO CONCLUÍDA` e o tamanho final.
5. Acionar `Testar carregamento do Gemma`.
6. Se falhar, enviar a tela completa: ela agora mostra o caminho, tamanho, estado da cópia e erro do MediaPipe.

Não é necessário conceder permissões amplas de armazenamento: a seleção usa o Storage Access Framework do Android.
