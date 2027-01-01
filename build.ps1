# XiYingArmory 构建脚本 · 作者：xxhh
param(
    [string]$Server='C:\XiYingTest',
    [string]$Jdk='C:\Program Files\Java\jdk-27.0.1.0.3',
    [string]$BossJar=(Join-Path $PSScriptRoot '..\XiYingBoss\jars\XiYingBoss-0.13.4.jar')
)
$ErrorActionPreference='Stop'
Set-Location $PSScriptRoot
if(!(Test-Path $BossJar)){throw "XiYingBoss jar not found: $BossJar"}
$libs=@(Get-ChildItem "$Server\libraries" -Recurse -Filter '*.jar')
if(!($libs.Name -contains 'purpur-api-26.1.2.build.2587-stable.jar')){throw 'API mismatch'}
$cp=((@($BossJar)+$libs.FullName) -join ';').Replace('\','/')
$out=New-Item -ItemType Directory -Path ('out-'+[guid]::NewGuid().ToString('N'))
$classes=Join-Path $out.FullName 'classes'
New-Item -ItemType Directory $classes -Force|Out-Null
$files=Get-ChildItem src -Recurse -Filter '*.java' | ForEach-Object {$_.FullName}
& "$Jdk\bin\javac.exe" '-J-Dfile.encoding=UTF-8' -proc:none -encoding UTF-8 --release 25 -cp $cp -d $classes $files
if($LASTEXITCODE){throw 'compile failed'}
& "$Jdk\bin\jar.exe" --create --file XiYingArmory.jar -C $classes . -C $PSScriptRoot plugin.yml -C $PSScriptRoot legacy.txt -C $PSScriptRoot skills.txt
if($LASTEXITCODE){throw 'jar failed'}
Get-FileHash XiYingArmory.jar | Format-List
