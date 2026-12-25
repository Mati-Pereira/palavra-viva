# Licenças e origem do conteúdo de estudo (`study.db`)

O banco `app/src/main/assets/study/study.db` é uma compilação offline feita
por `tools/study/build_study_db.py` a partir das obras abaixo, com licenças
abertas que exigem atribuição e indicação de alterações. Nenhum texto foi
inventado, traduzido, resumido ou gerado por IA: apenas conversão de formato e
limpeza mecânica (markdown/links/ponteiros de tradução, espaços, pontuação,
parágrafos e bullets). O texto bíblico do app (BLIVRE, CC BY 3.0) foi usado
somente para validar livros/capítulos/versículos; ele não faz parte de
`study.db`.

Resumo:

| sourceId | Obra | Autor / atribuição | Licença | URL |
|---|---|---|---|---|
| `tyndale` | Tyndale Study Notes in Portuguese (TSNPT) | Tyndale House / Tyndale Open Resources | CC BY-SA 4.0 | https://git.door43.org/BurritoTruck/pt_tsn |
| `tn` | translationNotes pt-BR | Door43 World Missions Community | CC BY-SA 4.0 | https://git.door43.org/Door43-Catalog/pt-br_tn |
| `tq` | translationQuestions pt-BR | Door43 World Missions Community | CC BY-SA 4.0 | https://git.door43.org/Door43-Catalog/pt-br_tq |
| `tw` | translationWords pt-BR | Door43 World Missions Community | CC BY-SA 4.0 | https://git.door43.org/Door43-Catalog/pt-br_tw |
| `openbible` | OpenBible.info Cross References | OpenBible.info | CC BY 4.0 | https://www.openbible.info/labs/cross-references/ |
| `glossario` | Glossário Palavra Viva (`glossary.json`) | Palavra Viva | Obra própria do Palavra Viva | https://github.com/Mati-Pereira/palavra-viva |

## 1. Tyndale Study Notes in Portuguese (`tyndale`)

- **Fonte:** `ingredients/*.tsv` e `LICENSE.md` / `metadata.json` do
  repositório <https://git.door43.org/BurritoTruck/pt_tsn> (edição em
  português organizada no Door43/Burrito Truck).
- **Autoria e atribuição:** obra original de **Tyndale House**; crédito
  exigido pela licença: **“The original work by Tyndale House”**.
  `© Tyndale Open Resources 2022, CC BY-SA 4.0`.
- **Licença:** Creative Commons Attribution-ShareAlike 4.0 International
  (CC BY-SA 4.0), <https://creativecommons.org/licenses/by-sa/4.0/>.
  Texto exato encontrado em `ingredients/LICENSE.md`:
  > *Tyndale Study Notes in Portuguese*
  >
  > *© Tyndale Open Resources 2022, CC BY-SA 4.0*
  >
  > On the derivative work, you must indicate what changes you have made and
  > attribute the work as follows: “The original work by Tyndale House”. You
  > must also make your derivative work available under the same license
  > (CC BY-SA).
  >
  > Tyndale House® is a registered trademark of Tyndale House. … If you modify
  > a copy or translate this work, thereby creating a derivative work, you must
  > remove the Tyndale House® trademark.
  O `metadata.json` registra `copyright.shortStatements[0].statement` como
  `© Tyndale Open Resources 2022, CC BY-SA 4.0`.
- **Alterações feitas nesta compilação:** conversão das linhas dos TSV em
  registros da tabela `Commentary` (o campo `REF` virou capítulo/intervalo de
  versículos; anotações de um só capítulo receberam rótulos como `16` ou
  `16–21`, e introduções `Introdução`; uma anotação que abranja capítulos é
  dividida em uma linha por capítulo, com o rótulo original); remoção de
  marcação markdown de negrito e transformação de referências bíblicas em
  negrito como `**Gn 5.3-32**` para `Gn 5:3-32` (apenas dentro do negrito);
  conversão de `\n` literais em parágrafos (`\n\n`), bullets para `• `;
  normalização de espaços, pontuação e parênteses; geração de `searchText` em
  NFD, sem acentos e em minúsculas. 2 referências inválidas foram
  descartadas e 3 finais de intervalo foram limitados ao último versículo do
  capítulo. Não foi usada a marca Tyndale House nesta obra derivada.
- **Número de registros:** 11.775 linhas em `Commentary`.

## 2. translationNotes pt-BR (`tn`)

- **Fonte:** arquivos `/<livro>/<capítulo>/<versículo>.md` do repositório
  <https://git.door43.org/Door43-Catalog/pt-br_tn>.
- **Autoria:** Door43 World Missions Community (campo `creator` do
  `manifest.yaml`; contribuidores listados no mesmo manifesto).
- **Licença:** CC BY-SA 4.0 (<https://creativecommons.org/licenses/by-sa/4.0/>),
  conforme `LICENSE.md` e `rights: 'CC BY-SA 4.0'` no manifesto.
- **Alterações feitas nesta compilação:** cada seção `# ...` dos arquivos
  markdown virou uma linha de `Commentary` (título citado em `quote`, texto
  explicativo em `body`; o caminho do arquivo forneceu livro/capítulo/
  versículo e o rótulo); nas notas “Informação Geral”, “Conexão com o
  Texto” e variantes, o título foi omitido e o texto mantido; foram retiradas 8
  notas cujo corpo ficou vazio após a limpeza; removidos links markdown e
  `rc://`, ponteiros de jargão `(Veja: ...)`, `(Ver: ...)`, `(See: ...)` e
  `figs_...`/`translate_...`/etc., etiquetas `(UDB)`/`(UBD)`/`(ULB)` e
  marcadores `(?)`, mantendo o texto dos links; `T.A.:`, `TA:`, `(T.A.):` e
  variantes foram expandidos para `Tradução alternativa:`; bullets viraram
  `• `; espaços, aspas e pontuação foram normalizados; `searchText` foi gerado
  em NFD sem acentos e em minúsculas. **Não foi usada a fonte `uW_pt_tn`.**
- **Número de registros:** 19.333 linhas em `Commentary`. Esta obra derivada
  é disponibilizada sob CC BY-SA 4.0 com atribuição à Door43 World Missions
  Community.

## 3. translationQuestions pt-BR (`tq`)

- **Fonte:** arquivos `/<livro>/<capítulo>/<versículo>.md` do repositório
  <https://git.door43.org/Door43-Catalog/pt-br_tq>.
- **Autoria:** Door43 World Missions Community (campo `creator` do
  `manifest.yaml`).
- **Licença:** CC BY-SA 4.0 (<https://creativecommons.org/licenses/by-sa/4.0/>),
  conforme `LICENSE.md` e `rights: 'CC BY-SA 4.0'` no manifesto.
- **Alterações feitas nesta compilação:** os arquivos, que podem conter várias
  seções por versículo, foram divididos em perguntas individuais: cada título
  `# ...` virou `question` e o parágrafo abaixo virou `answer`; o caminho do
  arquivo forneceu livro/capítulo/versículo. Links, `rc://`, ponteiros de
  jargão, etiquetas `(UDB)` e `T.A.:`/`TA:` foram limpos/expandidos como em
  `tn`; bullets viraram `• `; espaços e pontuação foram normalizados.
- **Número de registros:** 15.233 linhas em `StudyQuestion`. Obra derivada sob
  CC BY-SA 4.0 com atribuição à Door43 World Missions Community.

## 4. translationWords pt-BR (`tw`)

- **Fonte:** arquivos `bible/{kt,names,other}/*.md` do repositório
  <https://git.door43.org/Door43-Catalog/pt-br_tw>.
- **Autoria:** Door43 World Missions Community (campo `creator` do
  `manifest.yaml`).
- **Licença:** CC BY-SA 4.0 (<https://creativecommons.org/licenses/by-sa/4.0/>),
  conforme `LICENSE.md` e `rights: 'CC BY-SA 4.0'` no manifesto.
- **Alterações feitas nesta compilação:** cada arquivo virou uma linha de
  `DictionaryEntry` com `entryKey = tw:<nome-do-arquivo-sem-.md>`; o primeiro
  termo do título `# ...` virou `term` e os demais sinônimos separados por
  vírgula/`ou` viraram `aliases` (separados por vírgula); a categoria foi
  mapeada de `kt` → `Conceitos`, `names` → `Nomes e lugares`, `other` →
  `Palavras`; o primeiro parágrafo útil virou `summary` e os demais viraram
  `body` (quando só havia um parágrafo, `body` repete `summary` para não ficar
  vazio — 51 entradas). Foram removidas as seções de sugestões de tradução
  (“Sugestões de tradução”, “Sugestões para tradução”, “Sugestões da Tradução”,
  “Sugestão de Traduções” e variantes maiúsculas/typos) até o fim do arquivo,
  listas finais de “Veja também”/Strong/palavras-chave, links e `rc://`,
  ponteiros `(Veja: ...)`/`(Ver: ...)`/`(See ...)`, `figs_...` e etiquetas de
  versão; foram corrigidos bullets da fonte iniciados por `. ` ou `* ` para
  `• `, títulos/corpo colados na mesma linha, espaços e pontuação; `searchText`
  foi gerado a partir de `term` + `aliases` + `summary` em NFD, sem acentos e
  em minúsculas. Nenhuma entrada foi descartada por estar em inglês ou sem
  texto utilizável (0 em inglês).
- **Número de registros:** 1.019 linhas em `DictionaryEntry`. Obra derivada
  sob CC BY-SA 4.0 com atribuição à Door43 World Missions Community.

## 5. OpenBible.info Cross References (`openbible`)

- **Fonte:** `cross_references.txt` de
  <https://www.openbible.info/labs/cross-references/> (cabeçalho do arquivo:
  `#www.openbible.info CC-BY 2026-12-21`).
- **Autoria:** OpenBible.info.
- **Licença:** Creative Commons Attribution 4.0 International (CC BY 4.0),
  <https://creativecommons.org/licenses/by/4.0/>.
- **Alterações feitas nesta compilação:** leitura do TSV de referências;
  exclusão de linhas com votos `<= 0` (3.293) e de 1 origem cujo versículo não
  existe na Bíblia do app; validação dos destinos contra a Bíblia do app
  (BLIVRE); seleção de até 15 destinos por versículo de origem, em ordem
  decrescente de votos e, em empate, pela ordem canônica (livro/capítulo/
  versículo); destinos que atravessam capítulos foram reduzidos ao versículo
  inicial e intervalos no mesmo capítulo foram preservados como
  `livro:cap:início-fim`; saída no formato compacto `livro:cap:vers[-fim]`
  separado por `;` na coluna `refs`. Nenhum voto ou destino novo foi criado.
- **Número de registros:** 29.320 linhas em `CrossReference` (278.748
  destinos). Obra derivada sob CC BY 4.0 com atribuição à OpenBible.info.

## 6. Glossário Palavra Viva (`glossario`)

- **Fonte:** `app/src/main/assets/study/glossary.json` (104 termos).
- **Autoria:** Palavra Viva (obra própria do aplicativo; não há indicação de
  licença de terceiros no repositório).
- **Licença:** Obra própria do Palavra Viva, usada no próprio aplicativo.
- **URL:** <https://github.com/Mati-Pereira/palavra-viva>.
- **Alterações feitas nesta compilação:** conversão da lista JSON em linhas de
  `DictionaryEntry` com `entryKey = gl:<termKey>`; `term`, `category`,
  `originalWord` e `summary` preservados; `body` recebeu `historicalContext`;
  `aliases` foi unido por vírgulas; `searchText` foi gerado de
  `term` + `aliases` + `summary` em NFD, sem acentos e em minúsculas.
- **Número de registros:** 104 linhas em `DictionaryEntry`.

## Normalizações comuns a todas as fontes

- `searchText` é sempre NFD, sem marcas diacríticas e em minúsculas:
  `quote+body` nos comentários e `term+aliases+summary` no dicionário.
- Texto plano com parágrafos separados por `\n\n`; bullets mantidos como `• `.
- Remoção de markdown de negrito/itálico e de links (mantendo o texto dos
  links), de links `rc://`, de ponteiros de jargão `(Veja: ...)`/`(See: ...)`
  e de `figs_...`/`translate_...`/`guidelines_...`/`writing_...`.
- `T.A.:`/`TA:`/`(T.A.):` expandidos para `Tradução alternativa:`.
- O banco é gerado de forma determinística (sem data/hora), com
  `page_size=4096`, `journal_mode=DELETE`, `VACUUM` e `user_version=1`.

## Nomes exibidos no aplicativo

Os títulos mostrados no app são descritivos e não são os nomes originais das
obras: “Notas de estudo bíblico” (`tyndale`), “Notas sobre o texto” (`tn`),
“Perguntas de estudo” (`tq`), “Dicionário bíblico” (`tw`) e “Referências
cruzadas” (`openbible`). A inicial dos verbetes de `tw` foi posta em maiúscula.
