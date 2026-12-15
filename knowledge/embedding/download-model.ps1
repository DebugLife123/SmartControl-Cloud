$ErrorActionPreference = 'Stop'
$root = Join-Path $PSScriptRoot '.models/bge-small-zh-v1.5'
New-Item -Type Directory -Force (Join-Path $root 'onnx') | Out-Null
$hashes = Get-Content -Raw (Join-Path $PSScriptRoot 'model-hashes.json') | ConvertFrom-Json
foreach ($file in 'config.json','tokenizer.json','tokenizer_config.json','onnx/model_quantized.onnx') {
    $target = Join-Path $root $file
    $name = Split-Path -Leaf $file
    if (Test-Path -LiteralPath $target) {
        if ((Get-FileHash $target).Hash -ne $hashes.PSObject.Properties[$name].Value) { throw "Digest mismatch for $file" }
        continue
    }
    $url = "https://modelscope.cn/models/Xenova/bge-small-zh-v1.5/resolve/master/$file"
    curl.exe --fail --location --retry 2 --silent --show-error --output "$target.part" $url
    if ($LASTEXITCODE) { throw "Model file download failed: $file" }
    if ((Get-FileHash "$target.part").Hash -ne $hashes.PSObject.Properties[$name].Value) { throw "Digest mismatch for $file" }
    Move-Item -LiteralPath "$target.part" -Destination $target
}
