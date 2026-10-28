# Benchmark de banco de dados

O script `benchmark_banco.py` cria um banco SQLite de teste e mede:

- tamanho do arquivo do banco;
- tempo e velocidade de inserção;
- espaço livre no disco;
- CPU e memória do processo/sistema, quando `psutil` está instalado.

## Como executar

```bash
python -m pip install psutil
python tools/benchmarks/benchmark_banco.py --rows 1000000 --batch-size 5000
```

Os arquivos `banco_teste.sqlite` e `metricas.csv` serão criados em
`tools/benchmarks/bench_output/` por padrão.

Para escolher outra pasta:

```bash
python tools/benchmarks/benchmark_banco.py --rows 500000 --output D:/temp/benchmark
```

Comece com um volume menor e aumente `--rows` gradualmente para evitar
consumir todo o espaço disponível no servidor.

## MySQL Workbench

Para testar o servidor MySQL usado pelo Workbench:

```bash
python -m pip install mysql-connector-python
python tools/benchmarks/benchmark_mysql.py --host 127.0.0.1 --user root --rows 100000
```

O script cria o banco `benchmark_teste`, recria a tabela `registros` e
mede o espaço ocupado no MySQL. A senha é pedida no terminal. Para não
digitar a senha, use a variável `MYSQL_PASSWORD` antes de executar.
