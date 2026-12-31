$ErrorActionPreference = 'Stop'
$root = (Resolve-Path (Join-Path $PSScriptRoot '..')).Path
$node = Join-Path $root '.tools/node-v24.24.0-win-x64/node.exe'
$maven = Join-Path $root '.tools/apache-maven-3.9.12/bin/mvn.cmd'
$jdk = Join-Path $root '.tools/jdk-21.0.13.1+2'
$repo = Join-Path $root '.tools/m2'
$base = @('-f', 'compose.yaml', '-f', 'compose.oidc-local.yaml')
$demo = $base + @('-f', 'compose.demo-local.yaml')
$portOpened = $false

function Assert-Exit([string] $step) {
    if ($LASTEXITCODE -ne 0) { throw "$step failed with exit code $LASTEXITCODE" }
}

function Protect-DemoSecrets {
    $paths = @((Get-ChildItem '.secrets/demo-users' -Filter '*.password').FullName) + @(
        (Resolve-Path '.secrets/demo-subjects.json').Path,
        (Resolve-Path '.secrets/demo-identity.sql').Path
    )
    $identities = @(
        [Security.Principal.WindowsIdentity]::GetCurrent().User,
        [Security.Principal.SecurityIdentifier]::new('S-1-5-18'),
        [Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
    )
    foreach ($path in $paths) {
        $acl = Get-Acl -LiteralPath $path
        $acl.SetAccessRuleProtection($true, $false)
        foreach ($identity in $identities) {
            $rule = [Security.AccessControl.FileSystemAccessRule]::new($identity, 'FullControl', 'Allow')
            $acl.SetAccessRule($rule)
        }
        Set-Acl -LiteralPath $path -AclObject $acl
    }
}

function Protect-SecretDirectory {
    $path = (Resolve-Path '.secrets').Path
    $acl = Get-Acl -LiteralPath $path
    $acl.SetAccessRuleProtection($true, $false)
    $identities = @(
        [Security.Principal.WindowsIdentity]::GetCurrent().User,
        [Security.Principal.SecurityIdentifier]::new('S-1-5-18'),
        [Security.Principal.SecurityIdentifier]::new('S-1-5-32-544')
    )
    foreach ($identity in $identities) {
        $rule = [Security.AccessControl.FileSystemAccessRule]::new(
            $identity, 'FullControl', 'ContainerInherit, ObjectInherit', 'None', 'Allow')
        $acl.SetAccessRule($rule)
    }
    Set-Acl -LiteralPath $path -AclObject $acl
}

Push-Location $root
try {
    $env:JAVA_HOME = $jdk
    & $node sigec-tests/provision-demo-keycloak.mjs --check
    Assert-Exit 'Fixture check'
    Protect-SecretDirectory
    $env:SIGEC_DEMO_WRAPPED = '1'
    & $node sigec-tests/provision-demo-keycloak.mjs --apply
    Assert-Exit 'Keycloak provisioning'
    Protect-DemoSecrets

    & docker compose @demo up -d --wait --pull never postgres
    Assert-Exit 'Temporary PostgreSQL access'
    $portOpened = $true
    $exists = & docker compose @demo exec -T postgres psql -X -A -t -U sigec_owner -d sigec `
        -c "SELECT count(*) FROM pg_database WHERE datname='sigec_demo'"
    Assert-Exit 'Demo database lookup'
    if ($exists.Trim() -eq '0') {
        & docker compose @demo exec -T postgres createdb -U sigec_owner sigec_demo
        Assert-Exit 'Demo database creation'
    }

    & $maven "-Dmaven.repo.local=$repo" -o -q -pl sigec-backend `
        '-Dtest=LocalDemoBootstrap' '-Dsigec.demo.local=true' test
    Assert-Exit 'Flyway demo migration'
    Get-Content -Raw -Encoding utf8 docs/kit/13_Donnees/seed_reference.sql | `
        & docker compose @demo exec -T postgres psql -X -q -v ON_ERROR_STOP=1 `
            -U sigec_owner -d sigec_demo
    Assert-Exit 'Reference fixture'
    Get-Content -Raw -Encoding utf8 .secrets/demo-identity.sql | `
        & docker compose @demo exec -T postgres psql -X -q -v ON_ERROR_STOP=1 `
            -U sigec_owner -d sigec_demo
    Assert-Exit 'OIDC identity mapping'
    & docker compose @demo exec -T postgres psql -X -A -t -U sigec_owner -d sigec_demo `
        -c "SELECT (SELECT count(*) FROM org.institution WHERE kind='BANK'),(SELECT count(*) FROM access.person),(SELECT count(*) FROM access.account),(SELECT count(*) FROM access.grant_record)"
    Assert-Exit 'Demo verification'
} finally {
    Remove-Item Env:SIGEC_DEMO_WRAPPED -ErrorAction SilentlyContinue
    if ($portOpened) {
        & docker compose @base up -d --wait --pull never postgres
        Assert-Exit 'Closing temporary PostgreSQL port'
    }
    Pop-Location
}
