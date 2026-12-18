# Toque Universal

[![Release](https://img.shields.io/github/v/release/krasnowolskidiogo-ops/toque-universal?color=3DDC84)](https://github.com/krasnowolskidiogo-ops/toque-universal/releases/latest)
[![Licença](https://img.shields.io/github/license/krasnowolskidiogo-ops/toque-universal)](LICENSE)
[![Android 10+](https://img.shields.io/badge/Android-10%2B-3DDC84?logo=android&logoColor=white)](https://developer.android.com/about/versions/10)
[![Offline por padrão](https://img.shields.io/badge/offline-por%20padr%C3%A3o-success)](#privacidade)
[![Sem anúncios](https://img.shields.io/badge/sem-an%C3%BAncios-blue)](#privacidade)

App Android nativo para trocar **toque de chamada, alarme, som de notificação e toque por contato** usando **qualquer arquivo de áudio** do celular.

Não é webapp, não precisa de computador ligado e não tem anúncios. As funções locais rodam offline; a aba **Músicas** usa a internet apenas para buscar prévias de 30s.

<p align="center">
  <img src="docs/screenshots/01-inicio.png" width="185" alt="Tela inicial">
  <img src="docs/screenshots/02-biblioteca.png" width="185" alt="Biblioteca de sons">
  <img src="docs/screenshots/06-musicas.png" width="185" alt="Aba Músicas">
  <img src="docs/screenshots/03-contatos.png" width="185" alt="Toque por contato">
  <img src="docs/screenshots/04-sistema.png" width="185" alt="Volumes e Não Perturbe">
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
- Aba **Músicas**: busca prévias de 30s no **Deezer** e no catálogo da **Apple Music** e importa direto para a biblioteca.
- **Vínculo com o Spotify por link**: o app identifica a música e procura a mesma faixa (prévia de 30s) para usar como toque; a faixa original abre no Spotify.
- Botão **Abrir no app** para Deezer, Apple Music e Spotify.

## Requisitos

- Android **10 (API 29)** ou superior.
- Permissão **"Alterar configurações do sistema"** (`WRITE_SETTINGS`) para trocar os sons padrão.
- Permissão de **contatos** apenas se quiser usar o toque por contato.
- Internet apenas para a aba **Músicas** (o resto do app funciona offline).

## Instalar

Baixe o APK mais recente em **[Releases](https://github.com/krasnowolskidiogo-ops/toque-universal/releases/latest)**.

1. Envie o APK para o celular (cabo, Drive, Telegram, etc.).
2. Abra o arquivo e permita "instalar apps desconhecidos" para o app que está abrindo o APK.
3. Abra o **Toque Universal** e toque em **Permitir agora** para liberar "Alterar configurações do sistema".
4. Escolha o áudio em **Toque**, **Alarme** ou **Notificação** — ou use a aba **Músicas** para buscar uma prévia online.

Via ADB:

```bash
adb install -r ToqueUniversal-1.1.0.apk
```

## Como funciona por dentro

- O áudio escolhido é **copiado** para a pasta pública `Ringtones/ToqueUniversal/` via `MediaStore`, com as flags de ringtone/alarme/notificação. Assim o próprio Android e o app de telefone conseguem ler o arquivo, e ele continua existindo mesmo se o app for desinstalado.
- A troca do som padrão usa `RingtoneManager.setActualDefaultRingtoneUri`, que exige `WRITE_SETTINGS`.
- O toque por contato grava `CUSTOM_RINGTONE` no contato via `ContactsContract`.
- A aba **Músicas** consulta as APIs públicas do **Deezer** e do **iTunes/Apple Search** e baixa a prévia de 30s direto para a pasta de toques.
- O vínculo do **Spotify** lê os metadados públicos do link colado e busca a mesma música no Deezer (ou na Apple) para obter a prévia. A faixa completa não é baixada: o botão **Abrir no app** usa o deep link do Spotify/Deezer/Apple.
- A permissão `INTERNET` é usada somente pela aba **Músicas**. Não há WebView, analytics, contas ou servidores próprios.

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

Versões usadas: AGP 8.7.3, Gradle 8.11.1, Kotlin 2.0.21, Compose BOM 2024.12.01, Coil 2.7.0, compileSdk 35, minSdk 29. Versão do app: **1.1.0**.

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
  MusicScreen.kt       aba Músicas (busca, prévias, link do Spotify)
  MusicApi.kt          Deezer, Apple/iTunes, metadados do Spotify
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
- A aba **Músicas** trabalha com prévias de **30 segundos** do Deezer e do catálogo Apple.
- O **Spotify** não permite baixar faixas nem fornece prévias para apps novos (desde nov/2024). Por isso o vínculo identifica a música pelo link e busca a prévia em outro catálogo; a faixa completa só toca no app do Spotify. O botão **Abrir no app** precisa do Spotify instalado; senão abre no navegador.
- **YouTube Music** não tem API pública de busca; não há integração além do link aberto externamente.
- Os catálogos online podem estar indisponíveis temporariamente ou retornar músicas sem prévia; nesse caso o app avisa e nada é importado.

## Privacidade

- Nenhum dado pessoal é coletado. Não há anúncios, analytics, contas ou servidores próprios.
- As funções locais (toque, alarme, notificação, contato, volumes e Não Perturbe) funcionam offline.
- A aba **Músicas** usa a internet apenas para: enviar o texto da busca ao Deezer/Apple, baixar a prévia de 30s e ler o link público colado do Spotify. Nenhum arquivo seu é enviado.
- Os áudios importados ficam na pasta pública de toques do próprio celular.

## Licença

Distribuído sob a licença **MIT**. Veja [LICENSE](LICENSE).
