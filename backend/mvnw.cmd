<# : batch portion
@REM ----------------------------------------------------------------------------
@REM Licensed to the Apache Software Foundation (ASF) under one
@REM or more contributor license agreements.  See the NOTICE file
@REM distributed with this work for additional information
@REM regarding copyright ownership.  The ASF licenses this file
@REM to you under the Apache License, Version 2.0 (the
@REM "License"); you may not use this file except in compliance
@REM with the License.  You may obtain a copy of the License at
@REM
@REM    http://www.apache.org/licenses/LICENSE-2.0
@REM
@REM Unless required by applicable law or agreed to in writing,
@REM software distributed under the License is distributed on an
@REM "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
@REM KIND, either express or implied.  See the License for the
@REM specific language governing permissions and limitations
@REM under the License.
@REM ----------------------------------------------------------------------------

@REM ----------------------------------------------------------------------------
@REM Apache Maven Wrapper startup batch script, version 3.3.2
@REM
@REM Optional ENV vars
@REM   MVNW_REPOURL - repo url base for downloading maven distribution
@REM   MVNW_USERNAME/MVNW_PASSWORD - user and password for downloading maven
@REM   MVNW_VERBOSE - true: enable verbose log; others: silence the output
@REM ----------------------------------------------------------------------------

@IF "%__MVNW_ARG0_NAME__%"=="" (SET __MVNW_ARG0_NAME__=%~nx0)
@SET __MVNW_CMD__=
@SET __MVNW_ERROR__=
@SET __MVNW_PSMODULEP_SAVE=%PSModulePath%
@SET PSModulePath=
@FOR /F "usebackq tokens=1* delims==" %%A IN (`powershell -noprofile "& {$scriptDir='%~dp0'; $script='%__MVNW_ARG0_NAME__%'; icm -ScriptBlock ([Scriptblock]::Create((Get-Content -Raw '%~f0'))) -NoNewScope}"`) DO @(
  IF "%%A"=="MVN_CMD" (SET __MVNW_CMD__=%%B) ELSE IF "%%A"=="MVNW_ERROR" (SET __MVNW_ERROR__=%%B)
)
@SET PSModulePath=%__MVNW_PSMODULEP_SAVE%
@SET __MVNW_PSMODULEP_SAVE=
@SET __MVNW_ARG0_NAME__=

@IF NOT "%__MVNW_ERROR__%"=="" (
  @ECHO Error: %__MVNW_ERROR__% >&2
  @EXIT /B 1
)
@IF "%__MVNW_CMD__%"=="" (
  @ECHO Error: Unable to determine Maven command from wrapper properties. >&2
  @EXIT /B 1
)

@CALL "%__MVNW_CMD__%" %*
@EXIT /B %ERRORLEVEL%
: end batch portion #>

$ErrorActionPreference = 'Stop'
if ($env:MVNW_VERBOSE -eq 'true') {
  $VerbosePreference = 'Continue'
}

# calculate distributionUrl
$propertiesPath = Join-Path $scriptDir '.mvn\wrapper\maven-wrapper.properties'
$distributionUrl = $null
foreach ($line in Get-Content $propertiesPath) {
  if ($line -match '^\s*distributionUrl\s*=\s*(.+?)\s*$') {
    $distributionUrl = $matches[1]
  }
}
if (-not $distributionUrl) {
  Write-Output "MVNW_ERROR=cannot read distributionUrl property in $propertiesPath"
  exit 0
}

$distributionUrlName = [System.IO.Path]::GetFileName($distributionUrl)
$distributionUrlNameMain = $distributionUrlName -replace '\.zip$','' -replace '-bin$',''
$MAVEN_USER_HOME = if ($env:MAVEN_USER_HOME) { $env:MAVEN_USER_HOME } else { Join-Path $env:USERPROFILE '.m2' }
$md5 = New-Object System.Security.Cryptography.MD5CryptoServiceProvider
$hash = ([System.BitConverter]::ToString($md5.ComputeHash([System.Text.Encoding]::UTF8.GetBytes($distributionUrl))) -replace '-','').ToLower()
$MAVEN_HOME = Join-Path $MAVEN_USER_HOME "wrapper\dists\$distributionUrlNameMain\$hash"
$MVN_CMD = Join-Path $MAVEN_HOME 'bin\mvn.cmd'

if (Test-Path $MVN_CMD) {
  Write-Output "MVN_CMD=$MVN_CMD"
  exit 0
}

$tempDir = Join-Path ([System.IO.Path]::GetTempPath()) ([System.Guid]::NewGuid().ToString())
New-Item -ItemType Directory -Path $tempDir -Force | Out-Null
try {
  $zipPath = Join-Path $tempDir $distributionUrlName
  [Net.ServicePointManager]::SecurityProtocol = [Net.SecurityProtocolType]::Tls12
  $webClient = New-Object System.Net.WebClient
  if ($env:MVNW_USERNAME -and $env:MVNW_PASSWORD) {
    $webClient.Credentials = New-Object System.Net.NetworkCredential($env:MVNW_USERNAME, $env:MVNW_PASSWORD)
  }
  $webClient.DownloadFile($distributionUrl, $zipPath)
  Add-Type -AssemblyName System.IO.Compression.FileSystem
  [System.IO.Compression.ZipFile]::ExtractToDirectory($zipPath, $tempDir)
  $extractedDir = Join-Path $tempDir $distributionUrlNameMain
  if (-not (Test-Path $extractedDir)) {
    Write-Output "MVNW_ERROR=cannot find extracted directory $extractedDir"
    exit 0
  }
  New-Item -ItemType Directory -Path $MAVEN_HOME -Force | Out-Null
  Move-Item -Path (Join-Path $extractedDir '*') -Destination $MAVEN_HOME -Force
  Write-Output "MVN_CMD=$MVN_CMD"
} finally {
  Remove-Item -Path $tempDir -Recurse -Force -ErrorAction SilentlyContinue
}
