# Auditoria pré-CI — JARVIS 1.3.0

Data: 2026-12-01 — revisão REV3

## Resultado

A árvore-fonte foi inspecionada estaticamente. Foram aplicadas correções pequenas e localizadas. O pacote está preparado para ser enviado a uma branch de teste, mas **não está aprovado para distribuição** porque a compilação Android completa e os testes Gradle ainda não foram executados.

## Correções aplicadas nesta auditoria e nas revisões REV2/REV3

1. **CalmariaCareProtocol:** corrigida a expressão regular de `péssimo/péssima`, que antes continha um espaço e não reconhecia essas formas. Foram acrescentados casos de regressão.
2. **Prompt do Gemma:** incluídos exemplos de `open_url` e `dial_phone`, ferramentas que já constavam do catálogo do agente, mas não estavam no prompt-base.
3. **CI:** o workflow passa a ser acionado também por push em `jarvis-3.0-dev`.
4. **Contexto do Gemma:** corrigido um defeito reproduzido em que o prompt montado chegava a 13.210 caracteres, embora o orçamento configurado fosse 8.192. O limite agora é rígido; o comando atual é reservado, a tela tem prioridade sobre memórias opcionais e o protocolo de acolhimento urgente tem prioridade sobre o contexto simbólico.
5. **Compatibilidade Kotlin e testes:** corrigida chamada nullable no conector de Agenda; corrigido teste de confirmação que misturava relógio artificial com timestamp real; os testes passaram a usar `requireNotNull` explicitamente.
6. **Documentação:** README e arquitetura alinhados à versão 1.3.0 e ao conjunto real de ferramentas.
7. **Sanitização de tela recuperada:** ocultação de CPF, CNPJ, e-mail, telefone e números longos semelhantes a cartões; aplicativos financeiros conhecidos não são inspecionados.
8. **Preenchimento protegido:** campos de senha, PIN, OTP, tokens e dados de pagamento são recusados no coordenador, no executor aprovado e no serviço de Acessibilidade.
9. **Memória protegida:** política bloqueia credenciais e exige revisão para dados pessoais/financeiros ou conteúdo originado da tela/importação. A camada de repositório também revalida a política antes de gravar.
10. **Workflow:** aceita licenças Android e instala explicitamente platform-tools, Android 35 e Build Tools 35.
11. **Cobertura adicional:** regressões para CNPJ, número longo semelhante a cartão, pacote Banco Inter, campos PIX/cartão e tokens Bearer.

## Verificações realizadas

- 54 arquivos Kotlin e 10 arquivos de teste identificados após a revisão REV3; pacote estruturalmente validado.
- Estrutura dos quatro módulos Gradle conferida: `app`, `core:ai`, `core:security`, `core:database`.
- Arquivos essenciais, wrapper Gradle e workflow presentes.
- XMLs do projeto analisados pelo parser XML: válidos.
- Workflow YAML analisado sintaticamente.
- Busca heurística por arquivos típicos de segredo (`.env`, JSON de configuração, keystore e JKS): nenhum encontrado no pacote.
- 33 métodos de teste JVM de `core:ai` e `core:security` compilados e executados manualmente com `kotlinc`: todos passaram. O harness utilizou uma implementação mínima compatível com as chamadas JUnit e um stub para a classe Android de OAuth; isso não equivale aos testes Gradle oficiais nem valida o módulo Android inteiro.
- Smoke checks adicionais de orçamento do prompt, ferramenta e classificação também passaram.
- 13 testes de regressão Kotlin das novas políticas de memória, sanitização de tela e bloqueio de preenchimento foram compilados e executados manualmente; todos passaram.
- Cenário de contexto extenso reproduzido antes da correção (13.210/8.192 caracteres) e novamente após a correção (8.192/8.192); a janela mínima também respeita o teto e preserva a orientação urgente e o comando atual.
- Tentativa de executar todos os testes Gradle, Lint e `assembleDebug`: bloqueada antes da inicialização do Gradle porque `services.gradle.org` não pôde ser resolvido (`UnknownHostException`). Não há distribuição Gradle 8.9 nem Android SDK neste ambiente.

## Pontos que continuam pendentes

1. GitHub Actions precisa executar os testes dos quatro módulos, Lint e `assembleDebug`.
2. Instalação e teste do APK em aparelho Android: importação do modelo correto, inferência Gemma local, conversa sem rede, voz, acessibilidade, aprovações, memória cifrada e lembretes.
3. A importação do modelo verifica tamanho e gravação, mas não valida hash/assinatura oficial do arquivo. Importar apenas de fonte confiável.
4. O reconhecimento de voz usa a preferência offline do Android; isso não garante que o provedor de reconhecimento seja inteiramente local.
5. Gemini Live e Google Agenda são caminhos remotos opcionais. O backend não está incluído neste pacote e não foi auditado; não considerar esses recursos validados.
6. O modelo e a compatibilidade de aceleração MediaPipe/GPU precisam ser confirmados no aparelho-alvo.

## Recomendação

Publicar somente em branch de teste (`jarvis-3.0-dev`) e aguardar CI verde. Não mesclar em `main`, não distribuir como release e não declarar funcionamento offline ponta a ponta até os testes no aparelho serem concluídos.
