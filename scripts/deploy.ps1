# Этап Deploy: проверка артефакта, резервная копия, копирование JAR и конфигураций.
param(
    [Parameter(Mandatory = $true)][string]$DeployDir,
    [ValidateSet('dev', 'test')][string]$Environment = 'dev',
    [string]$SourceJar = 'target\library-app.jar',
    [switch]$BreakConfig
)

$ErrorActionPreference = 'Stop'
try { [Console]::OutputEncoding = New-Object System.Text.UTF8Encoding($false) } catch { }

$jar = Join-Path $DeployDir 'application.jar'
$configDir = Join-Path $DeployDir 'config'
$backupDir = Join-Path $DeployDir 'backup'
$backupJar = Join-Path $backupDir 'previous-application.jar'
$backupConfig = Join-Path $backupDir 'config'
$stateFile = Join-Path $backupDir 'deploy-state.txt'
$configs = @('config\dev.properties', 'config\test.properties')

function Get-Sha([string]$Path) { (Get-FileHash -LiteralPath $Path -Algorithm SHA256).Hash }

function Copy-Checked([string]$From, [string]$To) {
    Copy-Item -LiteralPath $From -Destination $To -Force
    if ((Get-Sha $From) -ne (Get-Sha $To)) { throw "Контрольные суммы не совпали: $From -> $To" }
}

try {
    foreach ($file in @($SourceJar) + $configs) {
        if (-not (Test-Path -LiteralPath $file -PathType Leaf)) { throw "Не найден обязательный файл: $file" }
    }

    foreach ($dir in @($DeployDir, $configDir, $backupDir, $backupConfig)) {
        New-Item -ItemType Directory -Path $dir -Force | Out-Null
    }
    if (Test-Path -LiteralPath $stateFile) { Remove-Item -LiteralPath $stateFile -Force }

    # Резервная копия. Любая ошибка здесь прерывает развертывание ДО замены файлов.
    $hasBackup = Test-Path -LiteralPath $jar -PathType Leaf
    if ($hasBackup) {
        Copy-Checked $jar $backupJar
        Get-ChildItem -LiteralPath $configDir -Filter '*.properties' |
            ForEach-Object { Copy-Checked $_.FullName (Join-Path $backupConfig $_.Name) }
        Write-Host "BACKUP: предыдущая версия сохранена, SHA256=$(Get-Sha $backupJar)"
    } else {
        Write-Host 'BACKUP: это первое развертывание, предыдущей версии нет'
    }
    Set-Content -LiteralPath $stateFile -Value "HAS_BACKUP=$hasBackup" -Encoding ASCII
} catch {
    Write-Host "ОШИБКА DEPLOY (файлы приложения не изменялись): $($_.Exception.Message)"
    exit 1
}

try {
    Copy-Checked $SourceJar $jar
    foreach ($config in $configs) {
        Copy-Checked $config (Join-Path $DeployDir $config)
    }
    Write-Host "DEPLOY: JAR скопирован в $jar, SHA256=$(Get-Sha $jar)"
    Write-Host "DEPLOY: конфигурации dev и test скопированы в $configDir"
} catch {
    Write-Host "ОШИБКА DEPLOY при копировании: $($_.Exception.Message)"
    if ($hasBackup) {
        # Если JAR не был заменен (например, занят процессом), восстанавливать его не нужно
        if (-not (Test-Path -LiteralPath $jar) -or (Get-Sha $jar) -ne (Get-Sha $backupJar)) {
            Copy-Checked $backupJar $jar
        }
        Copy-Item -Path (Join-Path $backupConfig '*') -Destination $configDir -Force
        Write-Host 'ROLLBACK: предыдущая версия восстановлена'
    }
    exit 1
}

if ($BreakConfig) {
    $target = Join-Path $configDir "$Environment.properties"
    $text = (Get-Content -LiteralPath $target) -replace '^max\.books\.per\.reader=.*$', 'max.books.per.reader=abc'
    Set-Content -LiteralPath $target -Value $text -Encoding ASCII -ErrorAction Stop
    Write-Host "ЭКСПЕРИМЕНТ: конфигурация $target намеренно испорчена"
}

exit 0
