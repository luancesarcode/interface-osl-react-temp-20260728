# Simulador de bancada do OSLMeter3001A

`simulador_osl.py` é o equipamento simulado externo. A janela Tkinter deve ser
aberta separadamente e ocupa uma ponta de um par serial virtual. O aplicativo
Electron ocupa a outra ponta pelo backend serial.

```text
Tkinter (COM6) ⇄ par virtual ⇄ backend do aplicativo (COM7)
```

O Electron nunca inicia este programa e não possui um simulador operacional
embutido. Se o Tkinter e o equipamento físico estiverem desligados, o
aplicativo permanece desconectado.

## Instalação

```powershell
python -m pip install -r simulador\requirements.txt
```

## Uso com interface gráfica

Execute antes de abrir/conectar a aplicação:

```powershell
python simulador\simulador_osl.py --port COM6 --auto-connect
```

Ou use:

```text
Executar Simulador OSL.bat
```

Depois abra o aplicativo, selecione a outra ponta do par (COM7) e 115200 baud.
Não selecione COM6 nos dois programas.

## Torre de dosímetros

A janela permite escolher de 1 a 500 dosímetros e clicar em **Gerar e carregar
IDs**. Os IDs são únicos, possuem 10 dígitos e são reproduzíveis pela seed.

A lista mostra:

- posição na torre;
- ID do dosímetro;
- perfil previsto (`Ready to Use` ou `Need to Erase`);
- próximo item;
- item em leitura;
- quantidade restante.

Ao iniciar um ciclo, o Tkinter envia o ID pela serial antes da confirmação do
código de barras. Ao finalizar, o item é removido da torre. Se o processo for
interrompido, o item permanece disponível. Com a torre vazia, o simulador envia
o aviso correspondente e o backend encerra o ciclo sem gravar uma leitura.

Os IDs gerados pelo Tkinter são cadastrados automaticamente pelo backend com
fatores ECC neutros. A leitura fica identificada internamente como simulada
para auditoria.

No cenário `normal`, 25% dos IDs gerados recebem de forma determinística o
perfil **Need to Erase**. Esses cartuchos produzem contagens altas, exercitando
o fluxo de zeramento real do aplicativo. O percentual pode ser alterado entre
0 e 100 na interface do simulador ou por linha de comando. O mesmo ID conserva
o perfil enquanto a seed e o percentual forem mantidos.

O console exibe cada linha no formato:

```text
HH:MM:SS.mmm    RX/TX       frame serial
```

O horário é registrado no momento em que o dado é recebido ou enviado.

## Modo headless e cenários

```powershell
python simulador\simulador_osl.py --headless --port COM6 --quantity 10
python simulador\simulador_osl.py --need-erase-percent 40
python simulador\simulador_osl.py --scenario timeout_hp10 --seed 42 --speed 0.2
python simulador\simulador_osl.py --hp10 12000 --hp007 13000
python simulador\simulador_osl.py --list-scenarios
```

`--speed 1` mantém o ritmo nominal; valores menores aceleram os tempos.
`--record` grava frames RX/TX em JSONL.

O script reutiliza o protocolo e o motor em `backend\src\osl_backend`, sem
manter uma segunda implementação.

## Autoteste isolado

Este comando não abre porta serial:

```powershell
python simulador\simulador_osl.py --self-test
```
