# Attila Framework App

Aplicação desktop (versão 1.0.0) que apoia a aplicação do **Framework Attila** para avaliação da
acessibilidade de pessoas com deficiência visual em mundos virtuais 3D (metaverso). Funciona
**offline**, sem login, com os dados guardados localmente num banco **SQLite embutido**.

## Funcionalidades

- Cadastro de **virtual worlds** (com assets: texto, áudio, vídeo, imagem, modelo 3D, cena) e de
  **abordagens assistivas** (com abordagens iniciais já cadastradas).
- **Avaliações** com as fases do framework: análise da abordagem assistiva, análise do virtual
  world (checklists Likert 0–5 por categoria), testes com usuários (participantes anônimos P01, P02…)
  e relatório final.
- **Cálculo da acessibilidade**: critério = Likert/5; categoria = Σ/nº de critérios × 100; fase =
  média das 7 categorias; geral = média das fases com dados. Níveis: crítico (< 50%),
  insuficiente (50–80%) e adequado (≥ 80%). Recomendações automáticas para critérios com média ≤ 3.
- Relatório na tela, em **PDF** e impressão; exportação da lista de avaliações.
- **Importação/exportação** JSON (completa) e CSV (resumo), com prévia e lista de linhas inválidas.
- **Backup e restauração** (arquivo `.attila`), com cópia de segurança antes de restaurar, opção de
  desfazer e backup automático ao fechar (mantém os 5 mais recentes).
- **Recuperação** de rascunhos após fechamento inesperado; desfazer/refazer (Ctrl+Z / Ctrl+Y).
- **Acessibilidade**: temas claro, escuro e de alto contraste, inversão de cores, fontes
  (incluindo opções para dislexia), tamanho, zoom, espaçamento, contorno do texto, foco visível,
  redução de movimento, navegação completa por teclado e textos acessíveis para leitores de tela.
- Interface em português do Brasil (inglês parcial), tutorial inicial e ajuda integrada.

## Requisitos

- **JDK 21** (com `jpackage` para gerar instalador)
- **Maven 3.9+**
- Nenhum banco de dados para instalar: o arquivo SQLite é criado na primeira execução.

## Executar

```powershell
mvn javafx:run
```

Ou gere o jar único e execute:

```powershell
mvn -DskipTests package
java -jar target/attila-framework-app.jar
```

## Testes

```powershell
mvn verify
```

Roda os testes JUnit 5 (domínio, serviços, migrações e testes de integração sobre um SQLite
temporário) e a verificação de cobertura do JaCoCo (mínimo de 70% nas camadas de domínio e
aplicação). O relatório de cobertura fica em `target/site/jacoco/index.html`.

## Empacotar (instalador Windows)

```powershell
mvn -DskipTests package
jpackage --name "Attila Framework App" --app-version 1.0.0 `
  --input target --main-jar attila-framework-app.jar --main-class br.ufsc.egc.attila.Launcher `
  --type msi --win-menu --win-shortcut --dest dist
```

O tipo `msi`/`exe` exige o WiX Toolset instalado. Use `--type app-image` para gerar uma pasta sem
instalador.

## Onde ficam os dados

| Sistema | Pasta padrão |
|---|---|
| Windows | `%APPDATA%\AttilaFrameworkApp` |
| macOS | `~/Library/Application Support/AttilaFrameworkApp` |
| Linux | `$XDG_DATA_HOME/AttilaFrameworkApp` ou `~/.local/share/AttilaFrameworkApp` |

A pasta contém o banco `attila.db`, as preferências, os rascunhos, os logs e os backups. Opções:

- `-Dattila.dataDir=<pasta>`: usa outra pasta de dados.
- `-Dattila.portable=true` (ou um arquivo `portable.flag` ao lado do programa): modo portátil, com
  os dados na pasta `data/` do diretório atual.
- `-Dattila.dbFile=<arquivo>`: usa outro arquivo de banco.

O caminho em uso aparece em **Ajuda → Sobre** e em **Preferências**. O esquema do banco é criado
e atualizado automaticamente (migrações versionadas em `src/main/resources/br/ufsc/egc/attila/db/migration`).

## Arquitetura

```
br.ufsc.egc.attila
├── domain/          entidades, catálogo de critérios, cálculo, validação, interfaces de repositório
├── application/     serviços (casos de uso), preferências, backup, importação/exportação
├── infrastructure/  SQLite (JDBC), migrações, configuração de pastas, PDF
└── ui/              JavaFX: janela principal, telas, componentes, temas e i18n
```

`Composition` é o ponto único onde as dependências são montadas; `Launcher` inicia a aplicação.

## Licença

GNU GPL v3. Consulte o arquivo [LICENSE](LICENSE).
