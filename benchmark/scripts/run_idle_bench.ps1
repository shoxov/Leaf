param(
    [int]$Port = 25575,
    [string]$Label,
    [string]$DataDir,
    [int]$Runs = 2,
    [int]$Warmup = 30,
    [int]$Measure = 125
)
$ErrorActionPreference = 'Stop'
python "$PSScriptRoot\bench_idle.py" --port $Port --label $Label --data-dir $DataDir --runs $Runs --warmup $Warmup --measure $Measure
