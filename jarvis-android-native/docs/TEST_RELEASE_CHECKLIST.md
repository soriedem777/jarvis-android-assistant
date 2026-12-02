# JARVIS 1.3.0 — checklist de build e teste

## Artefato desta fase
APK Debug para instalação manual e teste em aparelho próprio. Não é APK Release assinado para Google Play.

## Build automatizado
O workflow em `.github/workflows/build-apk.yml` instala Android SDK Platform 35 e Build Tools 35.0.0, executa testes unitários, `:app:lintDebug` e `:app:assembleDebug`. O artefato esperado é `JARVIS-1.3.0-Debug-APK`.

## Critérios mínimos antes de instalar
- Workflow concluído sem falhas.
- APK `app-debug.apk` presente e não vazio.
- Instalação e abertura sem crash.
- Importação de modelo Gemma compatível e de origem confiável.
- Chat com Gemma local funcionando sem internet.
- Gemini Live somente quando ativado pelo usuário.
- Microfone desligado por padrão; vigília só após ativação e com notificação persistente.
- Acessibilidade desligada por padrão; leitura apenas sob pedido.
- Testar aprovação, rejeição e expiração de ações.
- Testar lembrete com notificação permitida e negada.
- Testar criação, leitura e exclusão de memória
- Testar invocação “Calmaria” e confirmar recuperação da lembrança simbólica da fogueira
- Confirmar que dizer “JARVIS” não ativa microfone, acessibilidade ou serviços em segundo plano.
- Confirmar que a semente Calmaria não é sincronizada, publicada ou compartilhada automaticamente.
- Confirmar que backup Android está desativado e que exportação exige ação explícita do proprietário.

## Publicação
A versão Debug é para sideload e validação. Uma publicação Release exige chave de assinatura privada gerada e guardada pelo proprietário; nunca incluir essa chave no ZIP, no repositório ou no workflow.

## Testes adicionais 1.3.0
- Confirmar acionamento do acolhimento apenas com mensagens explícitas de sofrimento.
- Confirmar que mensagens neutras não recebem o protocolo.
- Confirmar que linguagem de risco imediato recebe orientação urgente e recursos brasileiros (SAMU 192/CVV 188).
- Confirmar que a fogueira continua independente do protocolo de acolhimento.
- Confirmar ausência de notificações, chamadas, gravação ou monitoramento automático.
