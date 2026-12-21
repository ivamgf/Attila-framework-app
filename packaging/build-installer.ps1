<#
.SYNOPSIS
    Gera o instalador Windows do Attila Framework App (jpackage + WiX 3).

.DESCRIPTION
    1. Compila e gera o jar único (mvn package; use -SkipTests para pular os testes).
    2. Monta um runtime Java enxuto (jlink) só com os módulos usados.
    3. Gera o instalador com:
       - atalho na Área de Trabalho e no Menu Iniciar (pasta "Attila");
       - ícone próprio no instalador, no programa e nos atalhos;
       - escolha da pasta de instalação e licença GPLv3 exibida na instalação;
       - código de atualização fixo: versões novas substituem a anterior.

    Pré-requisitos: JDK 21 (com jpackage), Maven e WiX Toolset 3.x (candle.exe/light.exe).
    O WiX pode estar no PATH ou ser indicado com -WixDir.

.EXAMPLE
    .\packaging\build-installer.ps1
.EXAMPLE
    .\packaging\build-installer.ps1 -Type msi -SkipTests -WixDir C:\tools\wix314
.EXAMPLE
    .\packaging\build-installer.ps1 -Type app-image   # pasta portátil, sem instalador (não exige WiX)
#>
param(
    [ValidateSet('exe', 'msi', 'app-image')]
    [string]$Type = 'exe',
    [string]$WixDir,
    [switch]$SkipTests
)

$ErrorActionPreference = 'Stop'
$root = Split-Path -Parent $PSScriptRoot
Set-Location $root

$appName    = 'Attila Framework App'
# Versão lida do pom.xml. O Windows Installer só instala por cima quando a versão
# é MAIOR que a instalada (mesma versão = erro 1638): suba a versão a cada pacote novo.
$appVersion = ([xml](Get-Content (Join-Path $root 'pom.xml') -Raw)).project.version
if ($appVersion -notmatch '^\d+\.\d+\.\d+$') { throw "Versão inválida no pom.xml: '$appVersion' (use X.Y.Z)." }
$vendor     = 'EGC/UFSC'
$mainJar    = 'attila-framework-app.jar'
$mainClass  = 'br.ufsc.egc.attila.Launcher'
$icon       = Join-Path $root 'src\main\packaging\windows\attila.ico'
# Mesmo código em todas as versões: o Windows trata a nova versão como atualização.
$upgradeUuid = '6f1d2c8e-7a4b-4c39-9e51-3b8a0d4f2a17'
# Módulos do runtime (jdeps + módulos carregados por reflexão: XML do logback, locale pt-BR, charsets)
$modules = 'java.base,java.desktop,java.logging,java.management,java.naming,java.prefs,java.sql,' +
           'java.xml,java.scripting,jdk.charsets,jdk.crypto.ec,jdk.jfr,jdk.localedata,jdk.unsupported,jdk.zipfs'

function Assert-Command($name, $hint) {
    if (-not (Get-Command $name -ErrorAction SilentlyContinue)) {
        throw "$name não encontrado. $hint"
    }
}

Assert-Command 'jpackage' 'Instale o JDK 21 e coloque a pasta bin no PATH (ou defina JAVA_HOME\bin no PATH).'
Assert-Command 'mvn' 'Instale o Maven 3.9+ e coloque-o no PATH.'
if ($Type -ne 'app-image') {
    if ($WixDir) { $env:PATH = "$WixDir;$env:PATH" }
    Assert-Command 'candle.exe' 'Instale o WiX Toolset 3.x (https://github.com/wixtoolset/wix3/releases) ou use -WixDir.'
}

if ($Type -ne 'app-image') {
    $installed = Get-ItemProperty 'HKLM:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*',
                                  'HKCU:\Software\Microsoft\Windows\CurrentVersion\Uninstall\*' -ErrorAction SilentlyContinue |
                 Where-Object { $_.DisplayName -eq $appName } | Select-Object -First 1
    if ($installed -and [version]$installed.DisplayVersion -ge [version]$appVersion) {
        Write-Warning ("A versão $($installed.DisplayVersion) já está instalada neste computador. " +
                       "O pacote $appVersion não vai instalar por cima: suba a versão no pom.xml " +
                       "ou desinstale a atual em 'Adicionar ou remover programas'.")
    }
}

Write-Host "==> Compilando e gerando o jar (versão $appVersion)" -ForegroundColor Cyan
$mvnArgs = @('-B', 'clean', 'package')
if ($SkipTests) { $mvnArgs += '-DskipTests' }
& mvn @mvnArgs
if ($LASTEXITCODE -ne 0) { throw 'Falha no build Maven.' }

# Pasta de entrada só com o jar único (evita levar arquivos de build para o instalador)
$inputDir = Join-Path $root 'target\jpackage-input'
$dest  = Join-Path $root 'dist'
Remove-Item $inputDir -Recurse -Force -ErrorAction SilentlyContinue
New-Item -ItemType Directory -Force $inputDir, $dest | Out-Null
Copy-Item (Join-Path $root "target\$mainJar") $inputDir

Write-Host "==> Gerando pacote ($Type)" -ForegroundColor Cyan
$jp = @(
    '--type', $Type,
    '--name', $appName,
    '--app-version', $appVersion,
    '--vendor', $vendor,
    '--description', 'Avaliação de acessibilidade de mundos virtuais 3D para pessoas com deficiência visual',
    '--copyright', 'GNU GPL v3',
    '--icon', $icon,
    '--input', $inputDir,
    '--main-jar', $mainJar,
    '--main-class', $mainClass,
    '--add-modules', $modules,
    '--jlink-options', '--strip-debug --no-header-files --no-man-pages',
    '--java-options', '-Dfile.encoding=UTF-8',
    '--dest', $dest
)
if ($Type -ne 'app-image') {
    $jp += @(
        '--win-shortcut',                 # atalho na Área de Trabalho
        '--win-menu',                     # atalho no Menu Iniciar
        '--win-menu-group', 'Attila',
        '--win-dir-chooser',              # permite escolher a pasta de instalação
        '--win-upgrade-uuid', $upgradeUuid,
        '--license-file', (Join-Path $root 'LICENSE'),
        '--about-url', 'https://github.com/ivamgf/Attila-framework-app'
    )
}
& jpackage @jp
if ($LASTEXITCODE -ne 0) { throw 'Falha no jpackage.' }

Write-Host "==> Pronto. Saída em: $dest" -ForegroundColor Green
Get-ChildItem $dest | Select-Object Name, @{ n = 'MB'; e = { [math]::Round($_.Length / 1MB, 1) } }
