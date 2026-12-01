# Changelog

Todas as mudanças relevantes deste projeto são documentadas aqui.
O formato segue [Keep a Changelog](https://keepachangelog.com/pt-BR/1.1.0/)
e o projeto adere ao [Versionamento Semântico](https://semver.org/lang/pt-BR/).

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

[1.0.0]: https://github.com/krasnowolskidiogo-ops/toque-universal/releases/tag/v1.0.0
