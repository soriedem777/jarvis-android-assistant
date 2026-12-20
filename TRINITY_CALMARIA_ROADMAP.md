# Trinity Calmaria — plano de implementação

Esta branch evolui a Trynnity existente sem substituir main nem trynnity-dev-livre.

## Base preservada
- Origem: trynnity-dev-livre
- Commit de origem: 80cbd2c0008379c4f29de892db19c594d5688778
- Backup: backup/trynnity-dev-livre-2026-12-20
- Desenvolvimento: trinity-calmaria

## Princípios
1. Nenhuma ação do dispositivo sem permissão Android concedida.
2. Ações que alteram dados exigem confirmação explícita antes da execução.
3. O plano inteiro é validado antes de iniciar, evitando execução parcial por falta de permissão ou confirmação recusada.
4. Falhas interrompem as etapas seguintes; cancelamento deve ser respeitado.
5. O histórico local minimiza dados e oculta segredos.
6. Nenhuma chave, token ou segredo entra no código ou em artefatos públicos.
7. Recursos existentes são integrados, não duplicados.
8. WhatsApp está fora do escopo.
9. A branch não será mesclada automaticamente em main.

## Entregas da primeira etapa
- Coordenador determinístico de planos de tarefas.
- Pré-validação de permissões e confirmação antes de executar ações.
- Registro de auditoria local limitado e com redação de dados sensíveis.
- Registro de habilidades com requisitos de permissão e estado habilitado.
- Testes unitários para os caminhos principais.
- Workflow separado para testar esta branch e produzir APK de depuração como artefato, sem publicar releases nem tocar na release de teste existente.

## Próximas etapas
### Etapa 2 — integração
- Conectar o coordenador à conversa e ao executor de ferramentas.
- Exibir plano, etapas, permissões necessárias e consequências.
- Implementar confirmação e botão de interrupção.
- Integrar o histórico de auditoria à interface.

### Etapa 3 — memória estruturada
- Categorias, origem, data, validade e controle individual.
- Migração compatível da memória atual.
- Centro de Memória com edição e exclusão.
- Consentimento explícito para informações sensíveis.

### Etapa 4 — habilidades e contexto
- Catálogo ligado às ferramentas existentes.
- Integração com agenda, rotinas, arquivos, localização aproximada opcional e serviços externos.
- Centro de permissões e integrações.

### Etapa 5 — multimodal e qualidade
- Fluxos para imagem, áudio, PDF e documentos.
- Avaliação e seleção de modelos por tarefa.
- Métricas locais de sucesso, falhas, latência e consumo.
- Testes de regressão e interface.

### Etapa 6 — publicação
- Corrigir identidade legal, termos e política com dados verdadeiros do responsável.
- Corrigir denúncia de conteúdo de IA e demais requisitos aplicáveis do Google Play.
- Assinatura de release com segredo externo ao repositório.
- AAB de produção, Data Safety, testes e revisão final.
- Não publicar em produção sem aprovação explícita.

## Critério de conclusão
Uma funcionalidade só está pronta quando integrada à interface e ao fluxo real, testada, trata permissões negadas, falhas e cancelamento, e não declara sucesso sem confirmação do resultado.
