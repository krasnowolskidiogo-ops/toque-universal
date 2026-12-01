# Toque Universal

[![Android CI](https://github.com/krasnowolskidiogo-ops/toque-universal/actions/workflows/android.yml/badge.svg)](https://github.com/krasnowolskidiogo-ops/toque-universal/actions/workflows/android.yml)
[![Release](https://img.shields.io/github/v/release/krasnowolskidiogo-ops/toque-universal?color=3DDC84)](https://github.com/krasnowolskidiogo-ops/toque-universal/releases/latest)
[![Licença](https://img.shields.io/github/license/krasnowolskidiogo-ops/toque-universal)](LICENSE)
[![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/10)
[![Sem internet](https://img.shields.io/badge/sem-internet-success)](#privacidade)

App Android nativo para trocar **toque de chamada, alarme, som de notificação e toque por contato** usando **qualquer arquivo de áudio** do celular.

Não é webapp, não abre navegador e não precisa de computador ligado. Tudo roda no aparelho, offline, sem anúncios e sem permissão de internet.

<p align="center">
  <img src="docs/screenshots/01-inicio.png" width="200" alt="Tela inicial">
  <img src="docs/screenshots/02-biblioteca.png" width="200" alt="Biblioteca de sons">
  <img src="docs/screenshots/03-contatos.png" width="200" alt="Toque por contato">
  <img src="docs/screenshots/04-sistema.png" width="200" alt="Volumes e Não Perturbe">
</p>

## Sumário

- [O que faz](#o-que-faz)
- [Requisitos](#requisitos)
- [Instalar](#instalar)
- [Como funciona por dentro](#como-funciona-por-dentro)
- [Compilar](#compilar)
- [Assinatura](#assinatura)
- [Estrutura](#estrutura)
- [Limitações](#limitações)
- [Privacidade](#privacidade)
- [Licença](#licença)

## O que faz

- Define o toque padrão de **chamada**, **alarme** e **notificação** com qualquer áudio (mp3, m4a, flac, ogg, opus, wav, aac, amr, midi, etc.).
- Reproduz o som antes de aplicar.
- Biblioteca dos áudios importados, com opção de aplicar o mesmo som em qualquer categoria.
- **Toque diferente por contato**, gravado no próprio contato do Android.
- Ajusta os volumes de mídia, toque, alarme e notificação.
- Alterna os modos do **Não Perturbe** quando o acesso é concedido.
- Atalhos para as configurações de som, notificações e tela do sistema.
- Tema claro, escuro ou automático.

## Requisitos

- Android **10 (API 29)** ou superior.
- Permissão **"Alterar configurações do sistema"** (`WRITE_SETTINGS`) para trocar os sons padrão.
- Permissão de **contatos** apenas se quiser usar o toque por contato.

## Instalar

Baixe o APK mais recente em **[Releases](https://github.com/krasnowolskidiogo-ops/toque-universal/releases/latest)**.

1. Envie o APK para o celular (cabo, Drive, Telegram, etc.).
2. Abra o arquivo e permita "instalar apps desconhecidos" para o app que está abrindo o APK.
3. Abra o **Toque Universal** e toque em **Permitir agora** para liberar "Alterar configurações do sistema".
4. Escolha o áudio em **Toque**, **Alarme** ou **Notificação**.

Via ADB:

```bash
adb install -r ToqueUniversal-1.0.apk
```

## Como funciona por dentro

- O áudio escolhido é **copiado** para a pasta pública `Ringtones/ToqueUniversal/` via `MediaStore`, com as flags de ringtone/alarme/notificação. Assim o próprio Android e o app de telefone conseguem ler o arquivo, e ele continua existindo mesmo se o app for desinstalado.
- A troca do som padrão usa `RingtoneManager.setActualDefaultRingtoneUri`, que exige `WRITE_SETTINGS`.
- O toque por contato grava `CUSTOM_RINGTONE` no contato via `ContactsContract`.
- O app **não** declara `INTERNET`, não tem analytics, contas ou servidores.
- Nada de WebView, servidor local ou navegador.

## Compilar

Pré-requisitos: **JDK 17** e **Android SDK 35**.

Com Android Studio: abra a pasta do projeto e rode **Run**.

Por linha de comando:

```bash
./gradlew assembleDebug
```

No Windows:

```bat
gradlew.bat assembleDebug
```

O APK sai em `app/build/outputs/apk/debug/`.

Versões usadas: AGP 8.7.3, Gradle 8.11.1, Kotlin 2.0.21, Compose BOM 2024.12.01, compileSdk 35, minSdk 29.

O workflow em [`.github/workflows/android.yml`](.github/workflows/android.yml) compila o APK de debug a cada push e o disponibiliza como artefato.

## Assinatura

A keystore e o arquivo `keystore.properties` **não são versionados**. Para gerar um release assinado:

```bash
cp keystore.properties.example keystore.properties
# preencha storePassword e keyPassword
./gradlew assembleRelease
```

Também é possível usar as variáveis de ambiente `TOQUE_STORE_PASS` e `TOQUE_KEY_PASS`.

> Guarde a keystore em local seguro. Atualizações futuras precisam ser assinadas com a mesma chave para instalar por cima.

## Estrutura

```
app/src/main/java/com/toqueuniversal/
  MainActivity.kt      Activity única (Compose, edge-to-edge)
  App.kt               navegação, permissões, fluxo de importação
  Data.kt              MediaStore, RingtoneManager, contatos
  AudioPreview.kt      player de prévia
  HomeScreen.kt        toque / alarme / notificação
  LibraryScreen.kt     biblioteca de sons
  ContactsScreen.kt    toque por contato
  SystemScreen.kt      volumes, Não Perturbe, atalhos, tema
  Theme.kt / Ui.kt     tema e componentes
```

## Limitações

- Em **Xiaomi/MIUI, Samsung One UI, Motorola** e alguns outros, o sistema pode pedir confirmação extra ou sobrescrever o toque depois. Isso é comportamento do fabricante, não do app.
- Android não permite definir som de notificação **por aplicativo** de fora; o app leva você às configurações do sistema. O som padrão de notificação é global e usado pelos apps que não definem canal próprio.
- Alguns aparelhos não deixam alterar o toque de contatos de contas somente leitura (ex.: contatos sincronizados de certas contas corporativas).
- O limite de importação é 60 MB por arquivo.
- Se o áudio não puder ser decodificado pelo Android, o app avisa em vez de aplicar um toque mudo.

## Privacidade

Nenhum dado sai do aparelho. O app não tem permissão de internet. Os áudios ficam na pasta pública de toques do próprio celular.

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE).
