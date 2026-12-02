# Integração seletiva do OpenPhoneUse ao JARVIS

## Decisão de arquitetura

O OpenPhoneUse foi analisado como projeto de referência (MIT). Ele é um aplicativo Android independente, com 464 arquivos Kotlin no pacote recebido, outro `applicationId` (`com.phoneuse`), `minSdk` 30, AGP/Kotlin/Compose recentes e arquitetura centrada em vários provedores remotos. O JARVIS mantém seu próprio `applicationId` (`com.stark.jarvis`), `minSdk` 26, Gradle 8.9, Kotlin 2.0.21 e, principalmente, o Gemma local como cérebro primário.

Não foi feita cópia integral nem inclusão de dependências do OpenPhoneUse. Isso evitará misturar duas aplicações, trocar o motor local por provedores remotos ou trazer permissões que o JARVIS não precisa.

## Conceitos incorporados na base 1.2.0 (integração iniciada na 1.1.0)

- Classificação de risco em camadas: ação proposta + rótulo do controle + rótulos próximos na tela.
- Contexto espacial de aproximadamente 96 dp para elevar o risco de botões sem rótulo próximos de textos como PIX, pagamento, senha ou exclusão.
- Correspondência por palavras inteiras, normalização de acentos e redução de falsos positivos.
- O nome do pacote é usado apenas como fallback para controles sem rótulo; não reduz o risco encontrado no texto.
- A classificação não substitui a autorização. Ações que alteram o aparelho continuam exigindo aprovação explícita e de uso único.
- A tela de permissões agora abre as configurações corretas para notificações e acessibilidade, em vez de mostrar interruptores que não podiam executar a operação prometida.

## Recursos deliberadamente não importados

| Recurso do OpenPhoneUse | Decisão no JARVIS | Motivo |
|---|---|---|
| Provedores Anthropic e outros modelos remotos | Não importar | Gemma local permanece o cérebro principal |
| SMS, leitura de mensagens, contatos e histórico de chamadas | Não importar | Exigem permissões e expõem dados pessoais; não são necessários para o teste inicial |
| Localização, geofencing e localização em segundo plano | Não importar | Aumentam a superfície de coleta e não fazem parte do escopo autorizado |
| Acesso amplo a arquivos (`MANAGE_EXTERNAL_STORAGE`) | Não importar | Evitar acesso irrestrito; usar SAF quando um recurso precisar de arquivo |
| Notification Listener / histórico de notificações | Não importar | Pode expor conteúdo privado de outros aplicativos |
| Overlay, VoiceInteraction e serviços de assistente substituto | Não importar | Maior superfície de ataque e dependência de comportamento específico do Android |
| Rotinas automáticas que executam ações fora da presença do usuário | Não importar | A aprovação do JARVIS precisa ser explícita e contextual |
| Escrita no Google Agenda e envio de e-mail | Bloqueados | O conector atual permanece em leitura/preparado, sem escrita |

## Limites desta entrega

A integração selecionada não equivale a portar os 464 arquivos do OpenPhoneUse. O loop de agente, os provedores, a UI, o banco de dados, os conectores e os serviços daquele aplicativo dependem de uma arquitetura própria. Copiá-los diretamente causaria colisões de pacote, APIs e dependências e não produziria um APK confiável.

O build completo continua pendente de execução em um ambiente com Gradle 8.9, Android SDK 35 e acesso aos repositórios Maven. Não declare esta versão pronta para distribuição antes de o GitHub Actions concluir testes e `assembleDebug`, seguido de instalação e teste no aparelho.

## Identificação

- JARVIS: versão 1.3.0 (candidata de teste)
- Gemma: motor principal local
- Gemini Live: modo remoto opcional e separado
- Ações externas: aprovação explícita e revalidação do alvo
- Previsão do tempo: permanece TODO
