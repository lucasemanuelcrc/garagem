# Motos da lista pronta

Levantamento de 30/12/2026. Os nomes vêm de páginas de notícias sobre a linha 2026 no Brasil; a
cilindrada (aproximada), o tipo e a corrente não vieram dessas páginas. Não é lista oficial: confira. O app
usa a cópia desta tabela em src/main/kotlin/Modelos.kt. **Sem corrente** quer dizer correia ou cardã, e nesses casos o app não cria o cuidado
"Corrente".

## Honda

| Modelo | cc | Tipo | Corrente |
|---|---|---|---|
| Pop 110i | 110 | urbana | sim |
| Biz 125 | 125 | urbana | sim |
| Elite 125 | 125 | scooter | **não** |
| CG 160 Start | 160 | urbana | sim |
| CG 160 Fan | 160 | urbana | sim |
| CG 160 Titan | 160 | urbana | sim |
| CG 160 Cargo | 160 | urbana | sim |
| PCX 160 | 160 | scooter | **não** |
| ADV 160 | 160 | scooter | **não** |
| NXR 160 Bros | 160 | trail | sim |
| XRE 190 | 190 | trail | sim |
| CB 300F Twister | 300 | urbana | sim |
| XR 300L Tornado | 300 | trail | sim |
| XRE 300 Sahara | 300 | trail | sim |
| CB 500 Hornet | 500 | urbana | sim |
| NX 500 | 500 | trail | sim |
| CB 650R | 650 | urbana | sim |
| CB 750 Hornet | 750 | urbana | sim |
| NC 750X | 750 | trail | sim |
| XL750 Transalp | 750 | trail | sim |
| X-ADV | 750 | scooter | sim |
| CB1000 Hornet | 1000 | urbana | sim |
| CBR 1000RR-R Fireblade | 1000 | esportiva | sim |
| CRF 1100L Africa Twin | 1100 | trail | sim |
| GL 1800 Gold Wing | 1800 | estradeira | **não** |

## Yamaha

| Modelo | cc | Tipo | Corrente |
|---|---|---|---|
| Fluo 125 | 125 | scooter | **não** |
| ZR 125 | 125 | scooter | **não** |
| Factor 150 | 150 | urbana | sim |
| Factor DX | 150 | urbana | sim |
| Fazer FZ15 | 150 | urbana | sim |
| Crosser 150 | 150 | trail | sim |
| R15 | 155 | esportiva | sim |
| Aerox 160 | 160 | scooter | **não** |
| NMax 160 | 160 | scooter | **não** |
| Fazer FZ25 | 250 | urbana | sim |
| Lander 250 | 250 | trail | sim |
| XMax 300 | 300 | scooter | **não** |
| R3 | 320 | esportiva | sim |
| MT-03 | 320 | urbana | sim |
| MT-07 | 690 | urbana | sim |
| Ténéré 700 | 690 | trail | sim |

## BMW

| Modelo | cc | Tipo | Corrente |
|---|---|---|---|
| G 310 R | 310 | urbana | sim |
| G 310 GS | 310 | trail | sim |
| C 400 X | 350 | scooter | **não** |
| F 800 GS | 900 | trail | sim |
| F 900 R | 900 | urbana | sim |
| F 900 GS | 900 | trail | sim |
| F 900 GS Adventure | 900 | trail | sim |
| S 1000 RR | 1000 | esportiva | sim |
| R 12 | 1170 | estradeira | **não** |
| R 12 G/S | 1170 | trail | **não** |
| R 1300 GS | 1300 | trail | **não** |
| R 1300 GS Adventure | 1300 | trail | **não** |
| R 1300 RT | 1300 | estradeira | **não** |
| K 1600 B | 1650 | estradeira | **não** |
| K 1600 GTL | 1650 | estradeira | **não** |
| R 18 | 1800 | estradeira | **não** |

## Ducati

| Modelo | cc | Tipo | Corrente |
|---|---|---|---|
| Hypermotard 698 Mono | 660 | trail | sim |
| Scrambler Icon | 800 | urbana | sim |
| Multistrada V2 S | 890 | trail | sim |
| Monster | 940 | urbana | sim |
| DesertX | 940 | trail | sim |
| Streetfighter V4 S | 1100 | urbana | sim |
| Panigale V4 | 1100 | esportiva | sim |
| Panigale V4 S | 1100 | esportiva | sim |
| Multistrada V4 S | 1160 | trail | sim |
| Multistrada V4 Rally | 1160 | trail | sim |
| Diavel V4 | 1160 | estradeira | sim |
## Como a cilindrada entra no app

Até 135 cc é "até 125"; até 200 cc, "150 a 160"; até 350 cc, "250 a 300"; acima disso, "400 ou mais".

Ficaram de fora as motos de motocross, que não têm hodômetro, e a Yamaha Neo's, elétrica, que não tem óleo.
