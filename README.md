# DNS Rápido

App Android que testa a latência real de resolução dos DNS públicos mais famosos do mundo e ajuda a configurar o DNS privado (DoT) do aparelho.

## Recursos
- 12 servidores: Cloudflare, Google, Quad9, AdGuard, OpenDNS, NextDNS, Control D, CleanBrowsing, Mullvad, Comodo, Yandex e Alibaba — com IPv4, hostname DoT e DoH.
- Teste de velocidade: consultas DNS reais (UDP porta 53, pacote construído manualmente), 1 aquecimento descartado + 6 rodadas por servidor com domínios variados, mediana/min/média e ranking ao vivo.
- Botões para copiar hostname do DNS privado e IP.
- Atalho para as configurações de DNS privado (com fallbacks).
- Só permissão INTERNET (normal, sem aviso ao usuário). Sem root, sem VPN.

## Precisão (honesto)
Mede latência de resolução DNS na sua rede naquele momento — não é velocidade de download. Resultados variam com Wi-Fi/dados móveis, horário e cache dos resolvedores. A mediana de 6 rodadas reduz ruído, mas diferenças de poucos ms não são significativas.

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
