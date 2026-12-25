# 📖 Palavra Viva

**Bíblia de estudo para Android, 100% offline e sem IA.** O app nem pede permissão de internet: comentários, referências, dicionário e textos pessoais ficam no aparelho. O botão "Pesquisar na internet" só abre o navegador.

## O que tem

- **Leitura:** seletor de livro e capítulo (aceita "jo 3:16"), destaques, marcadores, notas e tamanho de fonte
- **Estudo do versículo e do capítulo:** comentários, perguntas para refletir e referências cruzadas com o texto
- **Dicionário bíblico:** conceitos, nomes, lugares e costumes, reconhecidos também dentro de cada versículo
- **Biblioteca pessoal:** seus comentários, citações de outros autores e textos importantes, ligados ou não a uma passagem
- **Planos de leitura, progresso, lembrete diário e widget**

## Design

Os layouts de referência estão em [`design/biblia-app-layouts.html`](design/biblia-app-layouts.html) — 6 telas (Início, Leitura, Planos, Detalhe do plano, Progresso, Aparência) nos temas claro/sépia/escuro.

**Identidade visual:**
- Primária: índigo noturno `#1E1E4B` / fundo escuro `#12122A`
- Acento: dourado `#C9A227` (claro `#E3C565`)
- Temas: claro (papel `#FAF7F0`), sépia (`#F3E9D7`), escuro
- Tipografia: serifada (Crimson Pro / FontFamily.Serif) para a Escritura, sans para a UI

## Stack

- **Kotlin + Jetpack Compose** (Material 3)
- **Navigation Compose** — navegação com bottom bar
- **Room** (incluído) — banco local para Bíblia e progresso
- **DataStore** (incluído) — preferências de leitura
- minSdk 26 · targetSdk 35

## Estrutura

```
app/src/main/java/com/palavraviva/app/
├── data/
│   ├── bible/          importação do texto bíblico e dos planos
│   ├── local/          banco do usuário (Room): notas, destaques, biblioteca, progresso
│   ├── study/          banco de estudo embutido (somente leitura), dicionário e referências
│   ├── prefs/          preferências (DataStore)
│   └── repositories/
└── ui/
    ├── common/         componentes compartilhados
    ├── reader/         leitor e painéis de estudo
    └── screens/        início, estudo, planos, progresso e ajustes
```

## Conteúdo de estudo

`app/src/main/assets/study/study.db` é gerado por `tools/study/build_study_db.py` a partir de obras com licença aberta e conferido por `tools/study/check_study_db.py`. Autores, licenças e alterações feitas estão em [`LICENSES.md`](app/src/main/assets/study/LICENSES.md). Ao mudar o conteúdo, aumente `StudyDatabase.CONTENT_VERSION` e o `user_version` do arquivo: a cópia nova substitui a antiga sem tocar nos dados do usuário.

## Roadmap

- [x] Empacotar texto bíblico em formato estruturado (JSON → Room) — Bíblia Livre (BLIVRE), CC BY 3.0
- [x] Room: entidades `Book`, `Verse`, `ReadPlan`, `PlanDay` + progresso, destaques e notas
- [x] Persistir progresso real (marcar capítulos/dias) com streak e mapa de calor
- [x] Streak + notificação diária (WorkManager)
- [x] Widget "versículo do dia" (Glance)
- [x] Tela de leitura: destaque, marcadores e notas
- [x] Modo noite automático aplicado ao tema global

## Como rodar

Abra a pasta no **Android Studio** (Koala ou mais novo) e execute em um dispositivo/emulador — ou rode `./gradlew :app:assembleDebug` (wrapper será gerado pelo Studio na primeira abertura).
