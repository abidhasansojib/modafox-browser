# Contributing to ModaFox

Bug reports, pull requests, and translations are welcome.

## Reporting Bugs & Suggesting Features

1. Search existing [issues](https://github.com/abidhasansojib/modafox-browser/issues) before opening a new one.
2. Include your Android version, device model, ModaFox version, and clear reproduction steps.

## Pull Requests

1. Fork [abidhasansojib/modafox-browser](https://github.com/abidhasansojib/modafox-browser) and create a branch off `main`.
2. Follow the coding standards in [AGENTS.md](AGENTS.md) (100% Jetpack Compose + Material 3, no XML layouts or legacy views).
3. Test your changes with `./gradlew compileGithubDebugKotlin` (and on a physical device when changing UI or engine behavior).
4. Open a pull request against `main` with a concise summary of what changed and why.

For local SDK setup and build instructions, see [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md).

## Translations

1. Copy `app/src/main/res/values/strings.xml`.
2. Translate the text inside `<string>` tags without altering string names, XML structure, placeholders (`%s`, `%1$d`), or Unicode escapes (`\uXXXX`).
3. Save the file as `app/src/main/res/values-<lang>/strings.xml` (for example, `values-es/strings.xml` or `values-pt-rBR/strings.xml`).
4. Open a pull request with your translated file.
