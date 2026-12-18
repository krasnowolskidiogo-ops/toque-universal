# Changelog

Todas as mudanças relevantes deste projeto são documentadas aqui.
O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/)
e o projeto adere ao [Versionamento Semântico](https://semver.org/lang/pt-BR/).

## [1.1.0] - 2026-12-18

### Adicionado

- Aba **Músicas** com busca de prévias de 30s no **Deezer** e no catálogo da **Apple Music**.
- **Vínculo com o Spotify por link**: o app identifica a música e procura a mesma faixa (prévia) no Deezer/Apple.
- Importação direta das prévias para `Ringtones/ToqueUniversal`, com uso como toque, alarme ou notificação.
- Botão **Abrir no app** para Deezer, Apple Music e Spotify.
- Cache de capas com Coil.

### Alterado

- O app passa a declarar `INTERNET`, usada apenas pela aba Músicas. As demais funções continuam offline.
- Versão 1.1.0 (versionCode 2).

### Observação

- O Spotify não libera faixas completas nem prévias para apps novos; por isso o vínculo usa os metadados públicos do link e busca a prévia em outro catálogo.

## [1.0.0] - 2026-12-01

### Adicionado

- Definição de toque de chamada, alarme e notificação com qualquer arquivo de áudio.
- Importação via seletor do sistema (MediaStore), com cópia para `Ringtones/ToqueUniversal`.
- Prévia de áudio antes de aplicar.
- Biblioteca de sons com reaplicação em qualquer categoria e exclusão.
- Toque por contato via `ContactsContract.CUSTOM_RINGTONE`.
- Controle de volumes de mídia, toque, alarme e notificação.
- Alternância dos modos do Não Perturbe (com acesso concedido).
- Atalhos para as configurações de som, notificações e tela do sistema.
- Tema claro, escuro e automático.
- Fluxo de permissão de `WRITE_SETTINGS` com reaplicação pendente.
- Build de release assinado, com R8 e remoção de recursos não usados.

### Segurança e privacidade

- Sem permissão de `INTERNET`.
- Sem anúncios, analytics, contas ou servidores.
- Nenhum dado sai do aparelho.

[1.1.0]: https://github.com/krasnowolskidiogo-ops/toque-universal/releases/tag/v1.1.0
[1.0.0]: https://github.com/krasnowolskidiogo-ops/toque-universal/releases/tag/v1.0.0
