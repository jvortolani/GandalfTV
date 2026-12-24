#!/usr/bin/env python3
"""Regenera as playlists de filmes e séries direto da API Xtream do provedor.

Descobre os painéis/credenciais a partir das URLs já presentes nos arquivos
atuais e substitui o conteúdo por uma entrada por filme e uma por série.
Se um painel falhar, suas entradas antigas são mantidas.
"""
import json
import re
import sys
import urllib.parse
import urllib.request
from pathlib import Path

PLAYLISTS = Path("playlists")
ARQ_FILMES = PLAYLISTS / "Filmes-Series.m3u8"
ARQ_SERIES = PLAYLISTS / "Filmes-Series-2.m3u8"
URL_RE = re.compile(r"^(https?://[^/]+)/(movie|series)/([^/]+)/([^/]+)/\d+(\.\w*)?$")


def api(base, usuario, senha, action, tentativas=3):
    url = (
        f"{base}/player_api.php?username={urllib.parse.quote(usuario, safe='')}"
        f"&password={urllib.parse.quote(senha, safe='')}&action={action}"
    )
    req = urllib.request.Request(url, headers={"User-Agent": "CentralTV-Android"})
    for tentativa in range(tentativas):
        try:
            with urllib.request.urlopen(req, timeout=120) as resp:
                return json.load(resp)
        except Exception as exc:
            print(f"  {base} {action}: tentativa {tentativa + 1} falhou ({exc})",
                  flush=True)
    return None


def credenciais():
    paineis = {}
    for arq in (ARQ_FILMES, ARQ_SERIES):
        if not arq.exists():
            continue
        for linha in arq.read_text("utf-8", errors="ignore").splitlines():
            m = URL_RE.match(linha.strip())
            if m:
                paineis[(m.group(1), m.group(3), m.group(4))] = True
    return list(paineis)


def entradas_antigas(host):
    entradas = []
    for arq in (ARQ_FILMES, ARQ_SERIES):
        if not arq.exists():
            continue
        meta = None
        for linha in arq.read_text("utf-8", errors="ignore").splitlines():
            linha = linha.rstrip("\r\n")
            if linha.startswith("#EXTINF"):
                meta = linha
            elif linha.startswith("http"):
                if meta and host in linha:
                    entradas.append((meta, linha))
                meta = None
    return entradas


def mapa_categorias(lista):
    return {
        str(item.get("category_id")): (item.get("category_name") or "").strip()
        for item in lista or []
        if item.get("category_id") is not None
    }


def limpar(texto):
    return (texto or "").replace('"', "").strip()


def main():
    paineis = credenciais()
    if not paineis:
        print("Nenhum painel encontrado nos arquivos atuais — nada a fazer")
        return

    filmes = ["#EXTM3U"]
    series = ["#EXTM3U"]

    for base, usuario, senha in paineis:
        print(f"Painel {base} (usuário {usuario})")
        cats_filmes = mapa_categorias(api(base, usuario, senha, "get_vod_categories"))
        vod = api(base, usuario, senha, "get_vod_streams")
        cats_series = mapa_categorias(api(base, usuario, senha, "get_series_categories"))
        series_api = api(base, usuario, senha, "get_series")

        if not isinstance(vod, list):
            vod = None
        if not isinstance(series_api, list):
            series_api = None

        if vod is None or series_api is None:
            antigas = entradas_antigas(base)
            mantidas = [
                (m, u) for m, u in antigas
                if (vod is None and "/movie/" in u) or
                   (series_api is None and "/series/" in u)
            ]
            print(f"  API parcial/falhou — mantendo {len(mantidas)} entradas antigas")
            for meta, url in mantidas:
                destino = series if "/series/" in url else filmes
                destino += [meta, url]
            if vod is None and series_api is None:
                continue

        vistos_f, vistos_s = set(), set()
        total = 0
        for item in vod or []:
            sid = item.get("stream_id")
            nome = limpar(item.get("name"))
            if not nome or sid is None or sid in vistos_f:
                continue
            vistos_f.add(sid)
            cat_ids = item.get("category_ids") or [item.get("category_id")]
            cat = next(
                (cats_filmes[str(c)] for c in cat_ids
                 if str(c) in cats_filmes),
                "Filmes",
            )
            logo = limpar(item.get("stream_icon"))
            ext = limpar(item.get("container_extension")) or "mp4"
            filmes.append(
                f'#EXTINF:-1 tvg-name="{nome}" tvg-logo="{logo}" '
                f'group-title="{cat}",{nome}'
            )
            filmes.append(f"{base}/movie/{usuario}/{senha}/{sid}.{ext}")
            total += 1

        for item in series_api or []:
            sid = item.get("series_id")
            nome = limpar(item.get("name"))
            if not nome or sid is None or sid in vistos_s:
                continue
            vistos_s.add(sid)
            cat_ids = item.get("category_ids") or [item.get("category_id")]
            cat = next(
                (cats_series[str(c)] for c in cat_ids
                 if str(c) in cats_series),
                "Séries",
            )
            logo = limpar(item.get("cover"))
            series.append(
                f'#EXTINF:-1 tvg-name="{nome}" tvg-logo="{logo}" '
                f'group-title="{cat}",{nome}'
            )
            series.append(f"{base}/series/{usuario}/{senha}/{sid}.mp4")
            total += 1

        print(f"  {total} itens gerados")

    if len(filmes) + len(series) <= 10:
        print("Resultado vazio — mantendo arquivos atuais")
        return

    ARQ_FILMES.write_text("\n".join(filmes) + "\n", "utf-8")
    ARQ_SERIES.write_text("\n".join(series) + "\n", "utf-8")
    print(f"Filmes: {len(filmes) // 2} entradas | Séries: {len(series) // 2} entradas")


if __name__ == "__main__":
    sys.exit(main())
