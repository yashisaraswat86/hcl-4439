param([switch]$Start)
$ErrorActionPreference='Stop'
Set-Location (Join-Path $PSScriptRoot '..')

function RunChecked([string]$cmd,[string[]]$arguments) {
    & $cmd @arguments
    if ($LASTEXITCODE -ne 0) {
        throw "$cmd failed with exit code $LASTEXITCODE"
    }
}

if (!(Test-Path .env)) {
    throw 'Run python scripts/init-env.py first'
}

RunChecked python @('scripts/secret-check.py')
RunChecked docker @('info','--format','{{.ServerVersion}}')

$compose=@('compose','-p','hirenexus-stage','-f','compose.yaml','-f','compose.local.yaml')
$integrationCompose=$compose+@('-f','compose.test.yaml')

RunChecked docker ($integrationCompose+@('config','--quiet'))
RunChecked docker ($compose+@('build'))

if ($Start) {
    RunChecked docker ($compose+@('up','-d','--wait','--wait-timeout','420'))
    RunChecked docker ($integrationCompose+@('run','--rm','--no-deps','--build','backend-context-test'))
    RunChecked python @('scripts/smoke-test.py')
    RunChecked docker ($compose+@('ps'))
}