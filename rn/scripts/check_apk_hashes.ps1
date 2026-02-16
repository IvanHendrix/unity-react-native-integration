Add-Type -AssemblyName System.IO.Compression.FileSystem
$zip = 'E:\Dev\RnUnityTest\tmp_base.apk'
$entries = @(
  'assets/bin/Data/Managed/Metadata/global-metadata.dat',
  'lib/x86_64/libil2cpp.so',
  'lib/arm64-v8a/libil2cpp.so'
)
$z = [System.IO.Compression.ZipFile]::OpenRead($zip)
foreach ($e in $entries) {
  $entry = $z.Entries | Where-Object { $_.FullName -eq $e }
  if ($null -eq $entry) {
    Write-Output "$e | MISSING"
    continue
  }
  $tmp = 'E:\Dev\RnUnityTest\tmp_extract.bin'
  if (Test-Path $tmp) { Remove-Item $tmp -Force }
  [System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry, $tmp, $true)
  $hash = (Get-FileHash -Algorithm SHA256 $tmp).Hash
  Write-Output "$e | len=$($entry.Length) | hash=$hash"
  Remove-Item $tmp -Force
}
$z.Dispose()
