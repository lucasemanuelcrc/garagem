# garagem

Garagem virtual da sua moto, para Android. Você anota abastecimentos, manutenções e gastos, e o app diz o que vence e quando.

![Tela Hoje](docs/prototipos/telas/01-hoje.png)

## O que faz

- **Sua moto**: escolha o modelo numa lista de Honda, Yamaha, BMW e Ducati, ou escreva o nome. O Hoje desenha o tipo dela.
- **Hoje**: a próxima manutenção, quantos km faltam e a data prevista pelo seu ritmo de uso. Quem acabou de chegar responde de memória quando foi a última vez, e a conta começa no primeiro dia.
- **Revisões**: itens por km e por meses, documentos com vencimento e o histórico do que foi feito.
- **Calibragem**: as pressões da sua moto em números grandes para ler no posto, e um lembrete a cada 7, 15 ou 30 dias.
- **Gastos**: total do mês, custo por km, consumo e para onde foi o dinheiro.
- **Moto**: foto, serviços com a nota fotografada e um dossiê em PDF para a hora de vender.
- **Lembretes** com resposta direto na notificação e um **widget** com a próxima parada.

## Onde ficam os dados

- **No aparelho.** O app funciona inteiro sem conta e sem internet.
- **Na nuvem, se você quiser.** Entrando com o Google, uma cópia dos registros (sem as fotos) fica no Firestore, e só a sua conta lê.
- **Em arquivo.** Em Ajustes dá para guardar uma cópia com tudo e as fotos, e trazê-la de volta.
- **No backup do Android**, se ele estiver ligado no seu celular.

Para saber se há versão nova, o app consulta este repositório no GitHub ao ser aberto, no máximo uma vez a cada 5 minutos. Nada seu vai na consulta.

## Compilar

Kotlin, Jetpack Compose e Room. Precisa do JDK do Android Studio, do SDK 37 e do Gradle 9.9.

```sh
gradle testDebugUnitTest assembleRelease
```

A conta e a cópia na nuvem precisam de um `google-services.json` de um projeto do Firebase seu na raiz, com login do Google ligado e as regras de `firestore.rules`. Sem o arquivo, o app compila e funciona sem a conta.

A saída vai para `~/.prumo-garagem-build`, fora do projeto, por causa do limite de 260 caracteres do Windows. A versão release é assinada com a chave de depuração; publicar numa loja exige uma chave própria. Uma atualização só instala por cima se for assinada com a mesma chave.

Os intervalos de manutenção sugeridos são um ponto de partida. O manual da moto é quem manda.

## Protótipos

As telas desenhadas antes do código estão em [docs/prototipos](docs/prototipos). Os dados nelas são de exemplo.
