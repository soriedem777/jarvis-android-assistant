# JARVIS — Migração do motor Gemma para llama.cpp

## Arquitetura

- Modelo: Gemma 3 1B IT GGUF Q4_K_M, distribuído por `ggml-org/gemma-3-1b-it-GGUF`.
- Inferência: llama.cpp upstream, tag `b12760`, compilado via CMake/Android NDK.
- ABI inicial: `arm64-v8a`.
- Backend inicial: CPU (`n_gpu_layers = 0`); não inicializa OpenCL/Adreno.
- Diretório privado: `context.filesDir/models/gguf/`.
- Modelo recomendado: `gemma-3-1b-it-Q4_K_M.gguf`.
- Download: HTTPS Hugging Face, arquivo `.part`, validação de tamanho/cabeçalho GGUF, fsync e rename atômico.
- Importação: Android Storage Access Framework, mesma validação e destino privado.
- Estado `Ready` significa arquivo GGUF instalado e validado.
- Estado `Loaded` só é definido após criação do modelo e contexto nativos.

## Dependências de build

- Android NDK `27.2.12479018`
- CMake `3.22.1`
- llama.cpp `b12760`
- Android ABI `arm64-v8a`

O workflow do GitHub Actions instala NDK e CMake antes de executar Gradle.

## Caminhos no dispositivo

`/data/user/0/com.stark.jarvis/files/models/gguf/`

O caminho real deve ser consultado em runtime com `getModelsDirectory()`; não se deve hardcode o caminho `/data/user/0` em outros componentes.

## Modelo recomendado

`https://huggingface.co/ggml-org/gemma-3-1b-it-GGUF/resolve/main/gemma-3-1b-it-Q4_K_M.gguf`

Tamanho publicado pelo repositório: 806 MB. A primeira instalação exige internet. Depois de instalado, o modelo é carregado localmente e não necessita de API/cloud.

## Limitações explícitas da primeira implementação

- CPU-only; GPU/NPU não habilitados.
- Contexto limitado a 2048 tokens para manter consumo de RAM inicial controlado.
- A API `streamReply` emite a resposta completa; streaming token a token será uma etapa posterior.
- Download inicial não usa autenticação; repositório público.
- A compilação nativa ainda precisa ser validada no GitHub Actions e no aparelho. Não declarar o motor operacional até carregar e gerar uma resposta no JARVIS instalado.
- O antigo `GemmaLocalAIEngine`/MediaPipe permanece no código como referência de rollback, mas deixa de ser instanciado e a dependência MediaPipe é removida do módulo.

## Segurança / integridade

- Não aceita arquivos abaixo de 100 MiB ou acima de 8 GiB.
- Valida magic bytes `GGUF`.
- Download usa arquivo temporário e promoção atômica.
- O modelo fica em armazenamento privado do app.
- Não faz fallback para serviços remotos.
