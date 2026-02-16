Add-Type -AssemblyName System.IO.Compression.FileSystem
$apk='E:\Dev\RnUnityTest\android\app\build\outputs\apk\debug\app-debug.apk'
$entryPath='assets/bin/Data/Managed/Metadata/global-metadata.dat'
$z=[System.IO.Compression.ZipFile]::OpenRead($apk)
$entry=$z.Entries | Where-Object { $_.FullName -eq $entryPath }
$tmp='E:\Dev\RnUnityTest\tmp_extract.bin'
if(Test-Path $tmp){Remove-Item $tmp -Force}
[System.IO.Compression.ZipFileExtensions]::ExtractToFile($entry,$tmp,$true)
$hash=(Get-FileHash -Algorithm SHA256 $tmp).Hash
Write-Output "len=$($entry.Length) hash=$hash"
Remove-Item $tmp -Force
$z.Dispose()
