# DNS Rápido

App Android que testa a latência real de resolução dos DNS públicos mais famosos do mundo e ajuda a configurar o DNS privado (DoT) do aparelho.

## Recursos
- **Seu DNS atual** (v2, corrigido na v2.1): mostra o DNS privado ativo e os servidores da rede, destacando na lista o servidor que você já está usando.
- 14 servidores: Cloudflare, Google, Quad9, AdGuard, **GigaDNS 🇧🇷**, **UOL 🇧🇷**, OpenDNS, NextDNS, Control D, CleanBrowsing, Mullvad, Comodo, Yandex e Alibaba — com IPv4, IPv6, hostname DoT e DoH.
- Teste de velocidade em dois modos: **UDP** (porta 53, pacote construído manualmente, 6 rodadas) e **DoH** (HTTPS, 4 rodadas), sempre com 1 aquecimento descartado, taxa de sucesso, mínimo, média, mediana, p95 e ranking por mediana.
- **Histórico** dos últimos testes salvo só no aparelho, e botão para **compartilhar o resultado** em texto.
- Botões para copiar hostname do DNS privado, IP e IPv6.
- Atalho para as configurações de DNS privado (com fallbacks).
- Só duas permissões **normais** (concedidas automaticamente, sem aviso nem pedido ao usuário): INTERNET (para os testes de latência) e ACCESS_NETWORK_STATE (v2.1 — para ler os servidores DNS da rede atual e mostrar em "Seu DNS atual"; sem ela o Android bloqueia essa leitura). Nenhuma permissão perigosa/sensível. Sem root, sem VPN.

## Como interpretar os resultados
Cada servidor tem medições independentes para UDP/53 e DoH (HTTPS). Ao alternar o modo, o app recupera a última execução daquele protocolo na sessão. Histórico e compartilhamento identificam o protocolo. O tempo do DoH inclui o trabalho da conexão HTTPS, que pode ser reutilizada. Compare servidores dentro do mesmo modo e na mesma rede.

O app valida ID, flags, pergunta A/IN, contagens e limites da mensagem. Para contar como sucesso, a resposta precisa ter RCODE zero e um endereço IPv4 para o domínio consultado, direto ou via CNAME. As falhas aparecem por tipo nos cartões e no compartilhamento. Provedores sem DoH ficam fora das estatísticas desse modo.

A taxa de sucesso divide as resoluções válidas pelas tentativas após o aquecimento. Só as válidas entram nas latências. Para uma quantidade par de amostras, a mediana é a média das duas centrais. O p95 usa a posição ⌈0,95 × n⌉ na lista ordenada, contando a partir de 1. Com quatro ou seis rodadas, isso equivale ao maior tempo válido. Confira também a taxa de sucesso antes de escolher o servidor.

## Testes locais sem rede
Com o JDK 17, execute na raiz do projeto

```bash
out=$(mktemp -d)
javac --release 8 -encoding UTF-8 -d "$out" app/src/com/diego/dnsrapido/DnsMeasurement.java tests/TestDns.java
java -cp "$out" com.diego.dnsrapido.TestDns
```

## Como usar
1. Toque em "Testar todos".
2. No servidor mais rápido, toque em "Copiar DNS privado".
3. Toque em "Abrir DNS privado", escolha "Nome do host do provedor de DNS privado" e cole.

## Compilar
Requer JDK 17 + Android SDK (platform 34, build-tools 34): `./build.sh`


## Preparar uma release

O comando padrão `./build.sh` gera um APK para teste local. Não publique esse APK: se a chave local estiver ausente, o modo de teste pode gerar outra assinatura.

Para preparar um APK compatível com a assinatura das releases existentes, use a chave original guardada com segurança (não a inclua no Git) e indique um caminho de saída novo:

```bash
RELEASE=1 RELEASE_KEYSTORE=/caminho/seguro/chave-original.keystore \
  OUTPUT=/caminho/novo/dns-rapido-release.apk ./build.sh
```

O modo `RELEASE=1` nunca gera uma chave, verifica o SHA-256 do certificado, o pacote e a versão do APK, e recusa sobrescrever o arquivo de destino. O certificado esperado corresponde ao APK publicado atual. Isso preserva a compatibilidade desta distribuição existente, sem afirmar que uma chave de debug seja ideal para uma nova distribuição.

A publicação no GitHub continua manual e exige revisão: use uma nova versão e tag no commit exato utilizado para o build (`git rev-parse HEAD`), sem alterar tags existentes ou substituir downloads já publicados. Se uma tag/release já existe, interrompa e revise antes de publicar.

## Download
APK na aba [Releases](https://github.com/elt7/dns-rapido/releases).

```bash
git clone https://github.com/elt7/dns-rapido.git
```

## Licença
MIT — veja [LICENSE](LICENSE).
