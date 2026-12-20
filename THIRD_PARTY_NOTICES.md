# Avisos de terceiros

O Trynnity inclui código de outros projetos de código aberto. As licenças abaixo
exigem que os avisos de copyright e de permissão sejam mantidos nas cópias do código.

---

## LM Playground

Partes do código Android do Trynnity (motor de inferência local, download de modelos
e base da interface de conversa) derivam deste projeto.

```
MIT License

Copyright (c) 2024 Andriy Druk

Permission is hereby granted, free of charge, to any person obtaining a copy
of this software and associated documentation files (the "Software"), to deal
in the Software without restriction, including without limitation the rights
to use, copy, modify, merge, publish, distribute, sublicense, and/or sell
copies of the Software, and to permit persons to whom the Software is
furnished to do so, subject to the following conditions:

The above copyright notice and this permission notice shall be included in all
copies or substantial portions of the Software.

THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND, EXPRESS OR
IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF MERCHANTABILITY,
FITNESS FOR A PARTICULAR PURPOSE AND NONINFRINGEMENT. IN NO EVENT SHALL THE
AUTHORS OR COPYRIGHT HOLDERS BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER
LIABILITY, WHETHER IN AN ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM,
OUT OF OR IN CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
SOFTWARE.
```

---

## llama.cpp

Usado como submódulo em `core/llama.cpp` para rodar modelos no celular.
Licença MIT, Copyright (c) The ggml authors. O texto completo da licença
fica no próprio submódulo, em `core/llama.cpp/LICENSE`.

---

## Contorno do mapa mundi

`android/app/src/main/assets/trynnity_mundo.txt` foi gerado a partir de
[world.geo.json](https://github.com/johan/world.geo.json), em domínio público (The Unlicense).

## Dados ao vivo (baixados pelo app, sem chave)

- Terremotos: USGS Earthquake Hazards Program (domínio público, EUA).
- Tempestades: NASA EONET.
- Tempo local: Open-Meteo (CC BY 4.0) — https://open-meteo.com
- Notícias: Google Notícias (RSS) e os sites adicionados pelo usuário; os textos pertencem às respectivas fontes.

## Holograma da Trynnity

`android/app/src/main/assets/trynnity_holo.txt` (pontos e ligações do holograma do Modo Live)
foi gerado a partir da imagem da personagem Trynnity, fornecida pelo autor do projeto.
