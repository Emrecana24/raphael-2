# Raphael Codespaces Sunucu (v3)

Bu klasor uzak Codespaces (Linux) makinesinde `~/.raphael-cs/` altinda calisan bagimsiz HTTP koprusunun kaynak kodlarini ve mantigini icerir.

## Bilesenler ve Calisma Mantigi
- `server.py`: Sifir dis kutuphaneyle `0.0.0.0:7788` uzerinde `ThreadingHTTPServer` calistirir.
  - Kimlik: `Authorization: Bearer <secret.key>` veya `X-Raphael-Auth: Bearer <secret.key>`.
  - Acilis dizini (`def_cwd`): `merged_devcontainer.json` icindeki `workspaceFolder` yolunu okur; tum repolarla uyumludur.
  - `/health`: Durum, `cs` adi, `cwd`, `undo` sayisi ve aktif `cf_url` doner.
  - `/fs/*`: @tree, @list, @read, @search, @mkdir, @write, @patch, @move, @delete, @zip, @undo (12 adim) ve @pull/@attach indirme.
  - `/exec`, `/job/{id}`, `/kill/{id}`: Asenkron bash calistiricisi. `build_env()` ile `user-secrets-envs.json` icinden `GITHUB_TOKEN` yukler (`git push` / `gh` calisir).
  - `/cs/set_gist`: Uygulamadan alinan gizli Gist bilgisini `gist.json` (0600) olarak kaydeder.
- `csctl.sh`: Sunucu (`_loop`) ve tuneli (`_cfloop`) yonetir. Birincil `devtunnel`, yoksa 25s-180s backoff ile `cloudflared` acar.
- `gist_sync.py`: Acilan `cf.url` adresini gizli GitHub Gist (`tunnels.json`) uzerine yazar.
- `install.sh`: Yeni Codespaces makinesine sunucu + `docker-init.sh` kancasini kurar.

## Makineye Ozel Gizli Dosyalar (Repoya Konmaz)
- `~/.raphael-cs/secret.key`, `~/.raphael-cs/gist.json`, `~/.raphael-cs/dt.id`, `~/.local/share/DevTunnels`
