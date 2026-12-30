# garagem

Garagem virtual da sua moto, para Android. Você anota abastecimentos, manutenções e gastos, e o app diz o que vence e quando.

![Tela Hoje](docs/prototipos/telas/01-hoje.png)

## O que faz

- **Hoje**: a próxima manutenção, quantos km faltam e a data prevista pelo seu ritmo de uso.
- **Revisões**: itens por km e por meses, documentos com vencimento e o histórico do que foi feito.
- **Gastos**: total do mês, custo por km, consumo e para onde foi o dinheiro.
- **Moto**: foto, serviços com a nota fotografada e um dossiê em PDF para a hora de vender.
- **Lembretes** com resposta direto na notificação e um **widget** com a próxima parada.

Os dados ficam só no aparelho. Não há conta nem servidor.

## Compilar

Kotlin, Jetpack Compose e Room. Precisa do JDK do Android Studio, do SDK 37 e do Gradle 9.9.

```sh
gradle testDebugUnitTest assembleRelease
```

A saída vai para `~/.prumo-garagem-build`, fora do projeto, por causa do limite de 260 caracteres do Windows. A versão release é assinada com a chave de depuração; publicar numa loja exige uma chave própria.

Os intervalos de manutenção sugeridos são um ponto de partida. O manual da moto é quem manda.

## Protótipos

As telas desenhadas antes do código estão em [docs/prototipos](docs/prototipos). Os dados nelas são de exemplo.
