# Firmware simulador - Mega 2560

Este e um projeto PlatformIO separado do firmware original em
`firmware/Firmware_Mega_2560_Controlador_V44`. Ele simula os frames seriais do
OSLMeter3001A para testar a aplicacao pela COM5.

## Ligacao da chave

- Chave/botao entre `D22` e `GND`.
- O firmware usa `INPUT_PULLUP`: chave aberta = HIGH; fechada = LOW.
- Cada transicao de aberta para fechada adiciona 5 dosimetros virtuais.
- Para uma nova recarga, abra e feche a chave novamente.

LEDs opcionais, sempre com resistor de aproximadamente 220 ohms:

- `D23`: torre com itens disponiveis.
- `D24`: ciclo em andamento.
- `D13`: LED integrado, piscando durante o ciclo.

## Gravar pelo VS Code / PlatformIO

1. Abra esta pasta como projeto no VS Code: `firmware/Firmware_Mega_2560_Simulador`.
2. Confirme que a placa e o Arduino Mega 2560 e que a porta e `COM5`.
3. Use **PlatformIO: Upload** ou o botao **Upload**.
4. Feche o Serial Monitor do PlatformIO para liberar a COM5.
5. Na aplicacao, selecione `COM5` e `115200`.

A aplicacao deve ser conectada depois da gravacao. O ID inicial padrao dela,
`0080019824`, ja existe no banco do projeto. Os IDs simulados seguintes sao
enviados como fonte simulada e cadastrados automaticamente pelo backend.

A cada ciclo o firmware envia alternadamente um dosimetro **Need to Erase** e
dosimetros **Ready to Use**, para testar tambem o fluxo de zeramento. Depois de
cinco leituras, a aplicacao recebe a indicacao de torre vazia.

A velocidade de bancada esta em `SimulationSpeed = 0.20`. Para aproximar o
tempo real, altere para `1.00` e grave novamente.
