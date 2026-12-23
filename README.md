# DNS Rápido

App Android que testa a latência real de resolução dos DNS públicos mais famosos do mundo e ajuda a configurar o DNS privado (DoT) do aparelho.

## Recursos
- **Seu DNS atual** (v2, corrigido na v2.1): mostra o DNS privado ativo e os servidores da rede, destacando na lista o servidor que você já está usando.
- 14 servidores: Cloudflare, Google, Quad9, AdGuard, **GigaDNS 🇧🇷**, **UOL 🇧🇷**, OpenDNS, NextDNS, Control D, CleanBrowsing, Mullvad, Comodo, Yandex e Alibaba — com IPv4, IPv6, hostname DoT e DoH.
- Teste de velocidade em dois modos: **UDP** (porta 53, pacote construído manualmente, 6 rodadas) e **DoH** (HTTPS, 4 rodadas), sempre com 1 aquecimento descartado, mediana/min/média e ranking ao vivo.
- **Histórico** dos últimos testes salvo só no aparelho, e botão para **compartilhar o resultado** em texto.
- Botões para copiar hostname do DNS privado, IP e IPv6.
- Atalho para as configurações de DNS privado (com fallbacks).
- Só duas permissões **normais** (concedidas automaticamente, sem aviso nem pedido ao usuário): INTERNET (para os testes de latência) e ACCESS_NETWORK_STATE (v2.1 — para ler os servidores DNS da rede atual e mostrar em "Seu DNS atual"; sem ela o Android bloqueia essa leitura). Nenhuma permissão perigosa/sensível. Sem root, sem VPN.

## Precisão (honesto)
Mede latência de resolução DNS na sua rede naquele momento — não é velocidade de download. Resultados variam com Wi-Fi/dados móveis, horário e cache dos resolvedores. A mediana das rodadas reduz ruído, mas diferenças de poucos ms não são significativas. No modo DoH o tempo inclui a conexão HTTPS segura, então os números são maiores que no UDP — compare só dentro do mesmo modo.

## Como usar
1. Toque em "Testar todos".
2. No servidor mais rápido, toque em "Copiar DNS privado".
3. Toque em "Abrir DNS privado", escolha "Nome do host do provedor de DNS privado" e cole.

## Compilar
Requer JDK 17 + Android SDK (platform 34, build-tools 34): `./build.sh`

## Download
APK na aba [Releases](https://github.com/elt7/dns-rapido/releases).

```bash
git clone https://github.com/elt7/dns-rapido.git
```

## Licença
MIT — veja [LICENSE](LICENSE).
