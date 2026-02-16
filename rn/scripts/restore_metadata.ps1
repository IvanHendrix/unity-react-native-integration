$bak = 'E:\Dev\RnUnityTest\android\unityLibrary\src\main\assets\bin\Data\Managed\Metadata\global-metadata.dat.bak_new'
$dest = 'E:\Dev\RnUnityTest\android\unityLibrary\src\main\assets\bin\Data\Managed\Metadata\global-metadata.dat'
if (Test-Path $bak) {
  Copy-Item $bak $dest -Force
  Remove-Item $bak -Force
  (Get-FileHash -Algorithm SHA256 $dest).Hash
} else {
  'backup not found'
}
