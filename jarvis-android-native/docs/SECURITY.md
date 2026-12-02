# JARVIS Android — controles de segurança

- Gemma é local e permanece como cérebro principal.
- Conteúdo de tela e memória é dado não confiável; campos de senha são omitidos da leitura.
- Ferramentas permitidas são uma lista fechada; ferramentas desconhecidas são recusadas.
- Toda ação que altera a tela requer aprovação explícita, expira em 60 segundos e só pode ser consumida uma vez.
- A execução revalida pacote e identidade visível do elemento para impedir toque em alvo que mudou.
- O executor nunca interpreta a aprovação como autorização para uma ação diferente.
- Memórias novas têm título e conteúdo cifrados com AES-GCM e chave não exportável do Android Keystore.
- Backups Android foram desabilitados para não copiar dados privados sem política de retenção definida.
- Permissões de localização, leitura de calendário nativo, overlay e isenção de bateria foram removidas por não serem usadas pela implementação presente. Google Agenda usa OAuth próprio.
- Modo remoto requer HTTPS/WSS; token WebSocket não é colocado na URL nem registrado no Logcat.

## Limitações ainda abertas

- O servidor remoto Gemini Live não foi fornecido; é necessário adaptar e testar a validação do cabeçalho `Authorization`.
- A inferência e as ações ainda precisam de teste instrumentado em aparelho real.
- O serviço de Acessibilidade só implementa leitura textual, toque em elemento identificado, preenchimento e rolagem; não implementa screenshot/visão, gestos por coordenadas, leitura de notificações, SMS, chamadas ou rotinas recorrentes. Lembretes locais são inexactos e podem atrasar por economia de bateria.
- O armazenamento de memórias usa Room, ainda sem criptografia por campo; não armazene segredos, senhas ou códigos de autenticação.
