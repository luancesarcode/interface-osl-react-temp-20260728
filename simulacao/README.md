# Simulador OSLMeter3001A

Simulador de bancada com motor compartilhado pelo modo demonstração do backend. É compatível com o fluxo automático do Java e com os comandos técnicos usados pela interface Kivy.

## Duas formas de testar

### Demonstração interna — recomendada para a interface nova

Abra a aplicação Electron, mantenha **Fonte: Demonstração**, escolha um cenário e clique em Conectar. Não é necessário abrir este programa, instalar porta COM virtual ou conectar hardware.

Esse modo exercita:

```text
React → preload → Electron Main → JSON-RPC → Python → simulador → SQLite
```

### Simulador de bancada por porta COM

Use esta opção para testar o driver `pyserial`, o Java ou o Kivy.

Crie um par virtual, por exemplo:

```text
COM5 <-> COM6
```

- simulador: `COM6`;
- aplicação em modo Hardware, Java ou Kivy: `COM5`;
- configuração: 115200, 8N1, sem flow control.

## Instalação

```powershell
python -m pip install -r requirements.txt
```

## GUI

```powershell
python simulador_osl.py --port COM6 --baud 115200 --scenario normal_rapido
```

Ou execute:

```text
Executar Simulador OSL.bat
```

A GUI permite:

- selecionar cenário, seed e velocidade;
- configurar contagens HP(10), HP(0,07) e residuais;
- iniciar ciclo automático;
- confirmar barcode;
- zerar e ejetar;
- executar autoteste;
- executar leitura e zeramento técnicos do Kivy;
- injetar comando serial;
- acompanhar estado atual e próxima ação;
- exportar a sessão em JSONL.

## Modo headless

```powershell
python simulador_osl.py --port COM6 --scenario frames_fragmentados --headless
```

Gravando a sessão:

```powershell
python simulador_osl.py --port COM6 --headless --record sessoes\teste.jsonl
```

O launcher `Executar Simulador OSL Headless.bat` faz essa configuração.

## Gravação e reprodução

Reproduza os blocos TX de uma sessão gravada:

```powershell
python simulador_osl.py --port COM6 --replay sessoes\teste.jsonl --speed 1
```

Antes de usar uma sessão real, remova dados identificáveis.

## Cenários

Liste os cenários disponíveis:

```powershell
python simulador_osl.py --list-scenarios
```

Principais cenários:

```text
normal
normal_rapido
precisa_zerar
somente_zeramento
barcode_desconhecido
autoteste_alerta
autoteste_falha
falha_mecanica
timeout_hp10
timeout_hp007
desconexao_durante_ciclo
frames_fragmentados
frames_concatenados
frame_corrompido
frame_duplicado
frame_perdido
frame_desconhecido
ruido_serial
atraso_jitter
saturacao
```

Seed igual produz os mesmos valores aleatórios. Valores menores de `--speed` aceleram o ciclo.

## Compatibilidade Kivy

Comandos suportados:

```text
#S1%SC1001&  leitura
#S1%SC1010&  parada
#S1%SC1011&  zeramento
#S1%SC1100&  LED
```

A leitura técnica envia grupos `A`, `B`, `E`, `T` e `D`, sendo `D` o fechamento da amostra, como esperado pelo parser de `Interface_Leitora_python\interface_OSL.py`.

## Autoteste

```powershell
python simulador_osl.py --self-test
```

Esse teste valida o motor compartilhado, fragmentação e catálogo de cenários sem abrir GUI ou porta serial.

## Java legado

O launcher abaixo mantém o adaptador baseado em jSerialComm:

```powershell
.\Executar OSLMeter com Simulador.bat
```

O Java legado deve usar a outra ponta do par virtual.

