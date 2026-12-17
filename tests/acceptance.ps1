# Requires a disposable SmartERP instance against an EMPTY MySQL test database.
# Run with PowerShell 7. The script writes sample ERP records.
param([Parameter(Mandatory)][ValidateRange(1024,65535)][int]$Port,[switch]$Browser)
$ErrorActionPreference='Stop'
if($Port -eq 8082 -or !$env:ERP_ADMIN_PASSWORD){throw 'Use an isolated test port and set ERP_ADMIN_PASSWORD'}
$api="http://127.0.0.1:$port/api"
$login=Invoke-RestMethod "$api/auth/login" -Method Post -ContentType application/json -Body (@{username='admin';password=$env:ERP_ADMIN_PASSWORD}|ConvertTo-Json)
$h=@{Authorization="Bearer $($login.data.token)"}
function Invoke-Form($path,$d,$method='POST'){
 (Invoke-RestMethod "$api/erp/$path" -Headers $h -Method $method -ContentType application/json -Body ($d|ConvertTo-Json)).code
}
function Read-Report($path){(Invoke-RestMethod "$api/erp/$path" -Headers $h).data}
foreach($item in 'warehouses:WH01','partners:VEN01','skus:RAM16','skus:PC'){
 $t,$c=$item.Split(':')
 Invoke-Form "catalog/$t" @{code=$c;name=$c}
}
Invoke-Form orders @{doc='PO001';kind='BUY';partner='VEN01';wh='WH01';sku='RAM16';qty='100';price='100'}
Invoke-Form batches/PO001/approve @{}
Invoke-Form orders/PO001/post @{ref='IN001';qty='95'}
Invoke-Form orders/PO001/post @{ref='IN001';qty='95'}
Invoke-Form invoices @{invoice='FP01';doc='PO001';billed='100';price='100'}
if((Read-Report reconciliation).difference -ne 500){throw 'invoice'}
Invoke-Form orders/PO001/post @{ref='IN002';qty='5'}
if((Read-Report reconciliation).difference -ne 0){throw 'balance'}
Invoke-Form bom @{parent='PC';child='RAM16';units='2'} PUT
$plan=Read-Report 'plan?wh=WH01&sku=PC&qty=60'
if($plan[1].net -ne 20){throw 'MRP'}
Invoke-Form jobs @{job='W01';wh='WH01';sku='PC';qty=10}
Invoke-Form jobs/W01/start @{ref='JOBSTART';qty=0}
Invoke-Form jobs/W01/finish @{ref='J1';qty=6}
Invoke-Form jobs/W01/finish @{ref='J2';qty=4}
Invoke-Form payments @{ref='P1';doc='PO001';amount='9999.95'}
Invoke-Form payments @{ref='P1';doc='PO001';amount='9999.95'}
if((Read-Report summary).outstanding -ne 0.05){throw 'partial payment'}
Invoke-Form payments @{ref='P2';doc='PO001';amount='0.05'}
if((Read-Report summary).outstanding -ne 0){throw 'full payment'}
Invoke-Form batches @{doc='BATCH';kind='BUY';partner='VEN01';wh='WH01';lines=@(@{sku='PC';qty=1;price=1},@{sku='RAM16';qty=1;price=2})}
Invoke-Form batches/BATCH/reject @{}
if(@((Read-Report reports/orders)|Where-Object state -eq REJECTED).Count -ne 2){throw 'rejected order'}
$partner=(Read-Report catalog/partners)[0]
if(!$partner.enabled){throw 'partner status'}
Invoke-Form orders @{doc='SO001';kind='SALE';partner='VEN01';wh='WH01';sku='PC';qty='8';price='300'}
Invoke-Form orders/SO001/post @{ref='OUT01';qty='3'}
Invoke-Form orders/SO001/cancel/C01 @{}
$rows=Read-Report reports/stock
$rows|ConvertTo-Json
if($rows[0].available -ne 7 -or $rows[1].qty -ne 80){throw 'inventory'}
Invoke-Form orders @{doc='PO2';kind='BUY';partner='VEN01';wh='WH01';sku='RAM16';qty=20;price=1}
Invoke-Form batches/PO2/approve @{}
Invoke-Form orders/PO2/post @{ref='IN3';qty=20}
$handler=[System.Net.Http.HttpClientHandler]::new()
$handler.MaxConnectionsPerServer=16
$client=[System.Net.Http.HttpClient]::new($handler)
$client.DefaultRequestHeaders.Add('Authorization',$h.Authorization)
try{
  $watch=[Diagnostics.Stopwatch]::StartNew(); $requests=foreach($i in 1..200){
    $payload=@{doc="TEST$i";kind='SALE';partner='VEN01';wh='WH01';sku='RAM16';qty=1;price=10}|ConvertTo-Json
    $client.PostAsync("$api/erp/orders",[Net.Http.StringContent]::new($payload,[Text.Encoding]::UTF8,"application/json"))
  }
  $codes=foreach($job in $requests){[int]$job.GetAwaiter().GetResult().StatusCode}
  $watch.Stop(); $watch.ElapsedMilliseconds; $codes|Group-Object|Select-Object Count,Name
  if(($codes -eq 200).Count -ne 100 -or ($codes -eq 409).Count -ne 100){throw 'concurrency'}
  if((Read-Report reports/stock)[1].reserved -ne 100){throw 'reservation'}
  if((Read-Report depleted) -ne 1){throw 'depleted'}
}finally{$client.Dispose()}
if($Browser){
    $env:ERP_TEST_URL="http://127.0.0.1:$port/"
    node "$PSScriptRoot/browser.cjs"
    if($LASTEXITCODE){throw 'Browser checks failed'}
}
'QA PASS'
