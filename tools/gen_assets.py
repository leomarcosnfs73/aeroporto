"""Gera todos os recursos do mod Aeroporto: texturas, modelos, blockstates, modelos de item,
loot tables, tags, receitas e traduções.

Uso (na raiz do projeto):  python tools/gen_assets.py
Requer Pillow (pip install pillow). Tudo é determinístico: rodar de novo gera os mesmos arquivos.
Os nomes dos blocos precisam bater com os registros em Aeroporto.java.
"""
import json, math, os, random, shutil
from PIL import Image

MOD = 'aeroporto'
BASE = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
ASSETS = os.path.join(BASE, 'assets', MOD)
DATA = os.path.join(BASE, 'data', MOD)
TEX = os.path.join(ASSETS, 'textures', 'block')

LINE_MARKINGS = ['marking_center', 'marking_edge', 'marking_threshold', 'marking_arrow', 'marking_full_white',
                 'marking_taxi', 'marking_taxi_curve', 'marking_hold_short', 'marking_full_yellow']
YELLOW_MARKINGS = {'marking_taxi', 'marking_taxi_curve', 'marking_hold_short', 'marking_full_yellow'}
GLYPHS = ['0', '1', '2', '3', '4', '5', '6', '7', '8', '9', 'l', 'r', 'c']
LIGHT_COLORS = {'white': (255, 250, 225), 'blue': (70, 130, 255), 'red': (245, 45, 40),
                'green': (70, 235, 100), 'yellow': (255, 195, 40)}
# Símbolos da placa de taxiway, na ordem do valor "symbol" do blockstate (TaxiSignBlock.SYMBOLS).
# Luzes de obstáculo coloridas (a vermelha é a original 'obstruction_light'): cor, nome pt, nome en.
OBSTRUCTION_COLORS = {
    'white': ((255, 250, 235), 'Branca', 'White'), 'orange': ((255, 130, 20), 'Laranja', 'Orange'),
    'yellow': ((255, 215, 30), 'Amarela', 'Yellow'), 'lime': ((150, 255, 40), 'Verde-Limão', 'Lime'),
    'green': ((40, 220, 70), 'Verde', 'Green'), 'cyan': ((30, 230, 230), 'Ciano', 'Cyan'),
    'light_blue': ((110, 190, 255), 'Azul-Claro', 'Light Blue'), 'blue': ((50, 90, 255), 'Azul', 'Blue'),
    'purple': ((170, 70, 255), 'Roxa', 'Purple'), 'magenta': ((235, 60, 225), 'Magenta', 'Magenta'),
    'pink': ((255, 110, 190), 'Rosa', 'Pink'), 'brown': ((170, 100, 50), 'Marrom', 'Brown'),
    'light_gray': ((190, 190, 185), 'Cinza-Claro', 'Light Gray'), 'gray': ((120, 120, 122), 'Cinza', 'Gray'),
    'black': ((58, 56, 66), 'Preta', 'Black'),
}
SIGN_SYMBOLS = ['A', 'B', 'C', 'D', 'E', 'F', 'G', 'H', 'left', 'up', 'right', 'upleft', 'upright', 'PARE']

ALL_BLOCKS = []  # ordem da aba criativa (só para conferência)


# ---------------------------------------------------------------- utilidades
def write_json(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf-8', newline='\n') as f:
        json.dump(obj, f, indent=2, ensure_ascii=False)
        f.write('\n')


def clamp(v):
    return max(0, min(255, int(v)))


def new_img(h=16):
    return Image.new('RGBA', (16, h), (0, 0, 0, 0))


def save(name, img, anim=None):
    os.makedirs(os.path.dirname(os.path.join(TEX, name + '.png')), exist_ok=True)
    img.save(os.path.join(TEX, name + '.png'))
    if anim is not None:
        write_json(os.path.join(TEX, name + '.png.mcmeta'), {'animation': anim})


def noise(base, var, seed, specks=0.0, cracks=0):
    r = random.Random(seed)
    img = new_img()
    px = img.load()
    for y in range(16):
        for x in range(16):
            v = r.randint(-var, var)
            roll = r.random()
            if roll < specks:
                v += 22
            elif roll < specks * 1.6:
                v -= 16
            px[x, y] = tuple(clamp(base[i] + v) for i in range(3)) + (255,)
    for _ in range(cracks):
        x, y = r.randrange(16), r.randrange(16)
        dx, dy = r.choice([(1, 0), (0, 1), (1, 1), (1, -1)])
        for _ in range(r.randint(7, 12)):
            px[x % 16, y % 16] = (36, 35, 36, 255)
            if r.random() < 0.35:
                dx, dy = r.choice([(1, 0), (0, 1), (1, 1), (1, -1)])
            x, y = x + dx, y + dy
    return img


def shade(img, f):
    out = img.copy()
    px = out.load()
    for y in range(out.height):
        for x in range(16):
            c = px[x, y]
            px[x, y] = (clamp(c[0] * f), clamp(c[1] * f), clamp(c[2] * f), c[3])
    return out


# ---------------------------------------------------------------- fontes
FONT5x7 = {
    '0': ['01110', '10001', '10011', '10101', '11001', '10001', '01110'],
    '1': ['00100', '01100', '00100', '00100', '00100', '00100', '01110'],
    '2': ['01110', '10001', '00001', '00010', '00100', '01000', '11111'],
    '3': ['11110', '00001', '00001', '01110', '00001', '00001', '11110'],
    '4': ['00010', '00110', '01010', '10010', '11111', '00010', '00010'],
    '5': ['11111', '10000', '11110', '00001', '00001', '10001', '01110'],
    '6': ['00110', '01000', '10000', '11110', '10001', '10001', '01110'],
    '7': ['11111', '00001', '00010', '00100', '01000', '01000', '01000'],
    '8': ['01110', '10001', '10001', '01110', '10001', '10001', '01110'],
    '9': ['01110', '10001', '10001', '01111', '00001', '00010', '01100'],
    'A': ['01110', '10001', '10001', '11111', '10001', '10001', '10001'],
    'B': ['11110', '10001', '10001', '11110', '10001', '10001', '11110'],
    'C': ['01110', '10001', '10000', '10000', '10000', '10001', '01110'],
    'D': ['11100', '10010', '10001', '10001', '10001', '10010', '11100'],
    'E': ['11111', '10000', '10000', '11110', '10000', '10000', '11111'],
    'F': ['11111', '10000', '10000', '11110', '10000', '10000', '10000'],
    'G': ['01110', '10001', '10000', '10111', '10001', '10001', '01111'],
    'H': ['10001', '10001', '10001', '11111', '10001', '10001', '10001'],
    'L': ['10000', '10000', '10000', '10000', '10000', '10000', '11111'],
    'R': ['11110', '10001', '10001', '11110', '10100', '10010', '10001'],
}
FONT3x5 = {
    'P': ['110', '101', '110', '100', '100'],
    'A': ['010', '101', '111', '101', '101'],
    'R': ['110', '101', '110', '101', '101'],
    'E': ['111', '100', '110', '100', '111'],
}
ARROWS7 = {
    'up': ['0001000', '0011100', '0111110', '1101011', '0001000', '0001000', '0001000'],
    'upright': ['0011111', '0000011', '0000101', '0001001', '0010000', '0100000', '1000000'],
}


def arrow(name):
    a = ARROWS7.get(name)
    if a:
        return a
    if name == 'left':  # gira "up" 90° anti-horário
        up = ARROWS7['up']
        return [''.join(up[x][6 - y] for x in range(7)) for y in range(7)]
    if name == 'right':
        return [row[::-1] for row in arrow('left')]
    if name == 'upleft':
        return [row[::-1] for row in ARROWS7['upright']]
    raise KeyError(name)


# ---------------------------------------------------------------- texturas de pista
ASPHALT = noise((54, 54, 58), 5, 1, specks=0.07)
ASPHALT_WORN = noise((74, 72, 70), 9, 2, specks=0.10, cracks=3)
WHITE = (228, 228, 222)
YELLOW = (226, 178, 38)


def painted(mask, color, worn, seed):
    base = ASPHALT_WORN if worn else ASPHALT
    img = base.copy()
    px, bp = img.load(), base.load()
    r = random.Random(seed)
    for y in range(16):
        for x in range(16):
            if not mask(x, y):
                continue
            v = r.randint(-6, 6)
            c = [clamp(color[i] + v) for i in range(3)]
            if worn:
                if r.random() < 0.33:
                    continue
                b = bp[x, y]
                c = [clamp(c[i] * 0.72 + b[i] * 0.28) for i in range(3)]
            px[x, y] = tuple(c) + (255,)
    return img


def glyph_mask(ch):
    g = FONT5x7[ch.upper()]
    return lambda x, y: 3 <= x < 13 and 1 <= y < 15 and g[(y - 1) // 2][(x - 3) // 2] == '1'


MASKS = {
    'marking_center': lambda x, y: 6 <= x <= 9,
    'marking_edge': lambda x, y: x <= 3,
    'marking_threshold': lambda x, y: 2 <= x <= 5 or 10 <= x <= 13,
    'marking_arrow': lambda x, y: (6 <= x <= 9 and 7 <= y <= 15) or (1 <= y <= 7 and abs(x - 7.5) <= (y - 1) * 0.95 + 0.6),
    'marking_full_white': lambda x, y: True,
    'marking_taxi': lambda x, y: 7 <= x <= 8,
    'marking_taxi_curve': lambda x, y: 7.0 <= math.hypot(x + 0.5 - 16, y + 0.5 - 16) <= 9.0,
    'marking_hold_short': lambda x, y: y in (1, 2, 4, 5) or (y in (9, 10, 12, 13) and (x % 8) < 4),
    'marking_full_yellow': lambda x, y: True,
}


def gen_runway_textures():
    save('asphalt', ASPHALT)
    save('asphalt_worn', ASPHALT_WORN)
    for i, m in enumerate(LINE_MARKINGS):
        color = YELLOW if m in YELLOW_MARKINGS else WHITE
        save(m, painted(MASKS[m], color, False, 100 + i))
        save(m + '_worn', painted(MASKS[m], color, True, 200 + i))
    for i, g in enumerate(GLYPHS):
        save('marking_number_' + g, painted(glyph_mask(g), WHITE, False, 300 + i))


# ---------------------------------------------------------------- texturas de luzes e sinalização
def flat(color, var, seed):
    return noise(color, var, seed)


def lens(color, dim=1.0):
    img = new_img()
    px = img.load()
    for y in range(16):
        for x in range(16):
            d = math.hypot(x - 7.5, y - 7.5) / 10.6
            f = (1.15 - 0.45 * d) * dim
            c = [clamp(color[i] * f + (255 - color[i]) * 0.35 * max(0, 1 - d * 2) * dim) for i in range(3)]
            px[x, y] = tuple(c) + (255,)
    px[5, 4] = px[6, 4] = px[5, 5] = (255, 255, 255, 255) if dim > 0.5 else px[5, 4]
    return img


def strip(frames):
    img = new_img(16 * len(frames))
    for i, f in enumerate(frames):
        img.paste(f, (0, 16 * i))
    return img


def gen_light_textures():
    save('metal_dark', flat((62, 64, 68), 4, 10))
    save('metal_light', flat((178, 180, 186), 5, 11))
    save('light_pole', flat((214, 182, 44), 5, 12))
    for name, c in LIGHT_COLORS.items():
        save('lens_' + name, lens(c))

    # Luz de aproximação: 2 quadros (apagada, flash) e 8 fases com o flash em momentos diferentes.
    strobe = strip([lens((255, 255, 255)), lens((80, 82, 95), 0.9)])   # quadro 0 aceso (ícone e Distant Horizons)
    cycle = 12  # 8 fases + pausa
    for p in range(8):
        frames = [0 if i == p else 1 for i in range(cycle)]
        save(f'approach_light_{p}', strobe, {'frametime': 2, 'frames': frames})

    # Farol rotativo: feixe branco e, do lado oposto, verde. Cada lateral tem a animação deslocada
    # um quarto de volta, o que dá a ilusão de rotação.
    steps = 16
    for side, letter in enumerate('nesw'):
        frames = []
        for f in range(steps):
            ang = f / steps * 2 * math.pi
            w = max(0.0, math.cos(ang - side * math.pi / 2)) ** 6
            g = max(0.0, math.cos(ang + math.pi - side * math.pi / 2)) ** 6
            col = tuple(40 + w * 215 + g * 30 for _ in range(1))
            c = (40 + w * 215 + g * 30, 45 + w * 210 + g * 200, 45 + w * 210 + g * 60)
            frames.append(lens(c, 1.0))
        save(f'beacon_{letter}', strip(frames), {'frametime': 2})
    save('beacon_top', flat((40, 42, 46), 3, 13))

    # Luz de obstáculo: vermelha, pisca devagar.
    save('obstruction_light', strip([lens((255, 40, 30)), lens((90, 20, 20), 0.9)]),
         {'frames': [{'index': 0, 'time': 20}, {'index': 1, 'time': 20}]})
    for c, (rgb, _, _) in OBSTRUCTION_COLORS.items():
        dark = tuple(int(v * 0.33) for v in rgb)
        save(f'obstruction_light_{c}', strip([lens(rgb), lens(dark, 0.9)]),
             {'frames': [{'index': 0, 'time': 20}, {'index': 1, 'time': 20}]})

    # Biruta e cone.
    save('windsock_orange', flat((240, 112, 30), 6, 20))
    save('windsock_white', flat((236, 236, 232), 5, 21))
    save('cone_orange', flat((240, 100, 22), 6, 22))
    save('cone_white', flat((240, 240, 236), 4, 23))
    save('cone_base', flat((32, 32, 34), 3, 24))
    save('sign_casing', flat((38, 38, 40), 3, 25))


def gen_sign_textures():
    black, yellow, red, white = (22, 22, 22), (240, 196, 30), (200, 28, 28), (245, 245, 245)
    for i, sym in enumerate(SIGN_SYMBOLS):
        img = new_img()
        px = img.load()
        if len(sym) == 1:  # placa de posição: amarelo sobre preto, com borda amarela
            bg, fg = black, yellow
        elif sym == 'PARE':
            bg, fg = red, white
        else:  # placa de direção: preto sobre amarelo
            bg, fg = yellow, black
        for y in range(16):
            for x in range(16):
                px[x, y] = bg + (255,)
        # área visível: linhas 3..13 (11 px de altura)
        if len(sym) == 1:
            for x in range(16):
                px[x, 3] = px[x, 13] = fg + (255,)
            for y in range(3, 14):
                px[0, y] = px[15, y] = fg + (255,)
            g = FONT5x7[sym]
            for gy in range(7):
                for gx in range(5):
                    if g[gy][gx] == '1':
                        px[5 + gx, 5 + gy] = fg + (255,)
        elif sym == 'PARE':
            for ci, ch in enumerate(sym):
                g = FONT3x5[ch]
                for gy in range(5):
                    for gx in range(3):
                        if g[gy][gx] == '1':
                            px[ci * 4 + gx, 6 + gy] = fg + (255,)
        else:
            g = arrow(sym)
            for gy in range(7):
                for gx in range(7):
                    if g[gy][gx] == '1':
                        px[4 + gx, 5 + gy] = fg + (255,)
        save(f'taxiway_sign_{i}', img)


# ---------------------------------------------------------------- modelos
def t(name):
    return f'{MOD}:block/{name}'


def model(name, obj):
    write_json(os.path.join(ASSETS, 'models', 'block', name + '.json'), obj)


def item_model(name, parent):
    write_json(os.path.join(ASSETS, 'models', 'item', name + '.json'), {'parent': parent})


def blockstate(name, obj):
    write_json(os.path.join(ASSETS, 'blockstates', name + '.json'), obj)


def face_uv(f, frm, to):
    """UV automático do vanilla; se sair do sprite (elemento passa de 0..16), encaixa dentro dele."""
    (x1, y1, z1), (x2, y2, z2) = frm, to
    if f in ('north', 'south'):
        u, v = (x1, x2), (16 - y2, 16 - y1)
    elif f in ('east', 'west'):
        u, v = (z1, z2), (16 - y2, 16 - y1)
    else:
        u, v = (x1, x2), (z1, z2)

    def fit(a, b):
        if 0 <= a <= 16 and 0 <= b <= 16:
            return None
        return (0, min(16, b - a))

    fu, fv = fit(*u), fit(*v)
    if fu is None and fv is None:
        return None
    fu, fv = fu or u, fv or v
    return [fu[0], fv[0], fu[1], fv[1]]


def el(frm, to, tex, glow=False, faces=None, rot=None):
    faces = faces or {}
    e = {'from': frm, 'to': to, 'faces': {}}
    for f in ('north', 'east', 'south', 'west', 'up', 'down'):
        face = {'texture': faces.get(f, tex)}
        uv = face_uv(f, frm, to)
        if uv:
            face['uv'] = uv
        if f == 'down' and frm[1] == 0:
            face['cullface'] = 'down'
        e['faces'][f] = face
    if glow:
        e['forge_data'] = {'block_light': 15, 'sky_light': 15}
    if rot:
        e['rotation'] = rot
    return e


Y_ROT = {'north': 0, 'east': 90, 'south': 180, 'west': 270}


def facing_variants(model_for, extra=None):
    """extra: lista de (nome_prop, valores). model_for(**props) -> nome do modelo."""
    variants = {}
    combos = [{}]
    for prop, values in (extra or []):
        combos = [dict(c, **{prop: v}) for c in combos for v in values]
    for facing, y in Y_ROT.items():
        for c in combos:
            key = ','.join([f'facing={facing}'] + [f'{k}={v}' for k, v in c.items()])
            v = {'model': f'{MOD}:block/{model_for(**c)}'}
            if y:
                v['y'] = y
            variants[key] = v
    return {'variants': variants}


def simple(name, model_name=None):
    blockstate(name, {'variants': {'': {'model': f'{MOD}:block/{model_name or name}'}}})


def gen_runway_models():
    for name in ('asphalt', 'asphalt_worn'):
        model(name, {'parent': 'minecraft:block/cube_all', 'textures': {'all': t(name)}})
        simple(name)
        item_model(name, f'{MOD}:block/{name}')
        slab = name + '_slab'
        tx = {'bottom': t(name), 'top': t(name), 'side': t(name)}
        model(slab, {'parent': 'minecraft:block/slab', 'textures': tx})
        model(slab + '_top', {'parent': 'minecraft:block/slab_top', 'textures': tx})
        blockstate(slab, {'variants': {
            'type=bottom': {'model': f'{MOD}:block/{slab}'},
            'type=top': {'model': f'{MOD}:block/{slab}_top'},
            'type=double': {'model': f'{MOD}:block/{name}'}}})
        item_model(slab, f'{MOD}:block/{slab}')

    names = LINE_MARKINGS + ['marking_number_' + g for g in GLYPHS] + [m + '_worn' for m in LINE_MARKINGS]
    for n in names:
        side = 'asphalt_worn' if n.endswith('_worn') else 'asphalt'
        model(n, {'parent': 'minecraft:block/cube_bottom_top',
                  'textures': {'top': t(n), 'bottom': t(side), 'side': t(side), 'particle': t(side)}})
        blockstate(n, facing_variants(lambda n=n: n))
        item_model(n, f'{MOD}:block/{n}')


def gen_light_models():
    for c in LIGHT_COLORS:
        n = 'edge_light_' + c
        model(n, {'parent': 'minecraft:block/block', 'textures': {'particle': t('light_pole')},
                  'elements': [
                      el([5, 0, 5], [11, 1, 11], '#metal'),
                      el([7, 1, 7], [9, 6, 9], '#pole'),
                      el([6, 6, 6], [10, 9, 10], '#lens', glow=True),
                      el([6.5, 9, 6.5], [9.5, 10, 9.5], '#metal')],
                  }
              | {'textures': {'particle': t('light_pole'), 'metal': t('metal_dark'), 'pole': t('light_pole'),
                              'lens': t('lens_' + c)}})
        simple(n)
        item_model(n, f'{MOD}:block/{n}')

    # Luz de aproximação: lente virada para trás (para quem chega), sequência corre para FACING.
    model('approach_light_base', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('metal_dark'), 'metal': t('metal_dark'), 'pole': t('light_pole')},
        'elements': [
            el([5, 0, 5], [11, 1, 11], '#metal'),
            el([7, 1, 7], [9, 5, 9], '#pole'),
            el([5, 5, 5], [11, 10, 10], '#metal'),
            el([5.5, 5.5, 10], [10.5, 9.5, 11], '#lens', glow=True),
            el([6, 10, 6], [10, 11, 10], '#lens', glow=True)]})
    for p in range(8):
        model(f'approach_light_{p}', {'parent': f'{MOD}:block/approach_light_base',
                                      'textures': {'lens': t(f'approach_light_{p}')}})
    blockstate('approach_light', facing_variants(lambda phase: f'approach_light_{phase}',
                                                 [('phase', list(range(8)))]))
    item_model('approach_light', f'{MOD}:block/approach_light_0')

    model('rotating_beacon', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('metal_dark'), 'metal': t('metal_dark'), 'top': t('beacon_top'),
                     'n': t('beacon_n'), 'e': t('beacon_e'), 's': t('beacon_s'), 'w': t('beacon_w')},
        'elements': [
            el([4, 0, 4], [12, 3, 12], '#metal'),
            el([5, 3, 5], [11, 9, 11], '#n', glow=True,
               faces={'north': '#n', 'east': '#e', 'south': '#s', 'west': '#w', 'up': '#top', 'down': '#metal'}),
            el([6, 9, 6], [10, 10, 10], '#top')]})
    simple('rotating_beacon')
    item_model('rotating_beacon', f'{MOD}:block/rotating_beacon')

    model('obstruction_light', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('metal_dark'), 'metal': t('metal_dark'), 'lens': t('obstruction_light')},
        'elements': [
            el([6, 0, 6], [10, 2, 10], '#metal'),
            el([5.5, 2, 5.5], [10.5, 7, 10.5], '#lens', glow=True),
            el([7, 7, 7], [9, 7.5, 9], '#metal')]})
    simple('obstruction_light')
    item_model('obstruction_light', f'{MOD}:block/obstruction_light')
    for c in OBSTRUCTION_COLORS:
        n = f'obstruction_light_{c}'
        model(n, {
            'parent': 'minecraft:block/block',
            'textures': {'particle': t('metal_dark'), 'metal': t('metal_dark'), 'lens': t(n)},
            'elements': [
                el([6, 0, 6], [10, 2, 10], '#metal'),
                el([5.5, 2, 5.5], [10.5, 7, 10.5], '#lens', glow=True),
                el([7, 7, 7], [9, 7.5, 9], '#metal')]})
        simple(n)
        item_model(n, f'{MOD}:block/{n}')


def gen_sign_models():
    panel = el([0, 4, 6], [16, 15, 10], '#casing', glow=True)
    panel['faces']['north'] = {'texture': '#symbol', 'uv': [0, 3, 16, 14]}
    model('taxiway_sign_base', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('sign_casing'), 'casing': t('sign_casing'), 'metal': t('metal_light')},
        'elements': [el([2, 0, 7], [3, 4, 9], '#metal'), el([13, 0, 7], [14, 4, 9], '#metal'), panel]})
    for i in range(len(SIGN_SYMBOLS)):
        model(f'taxiway_sign_{i}', {'parent': f'{MOD}:block/taxiway_sign_base',
                                    'textures': {'symbol': t(f'taxiway_sign_{i}')}})
    blockstate('taxiway_sign', facing_variants(lambda symbol: f'taxiway_sign_{symbol}',
                                               [('symbol', list(range(len(SIGN_SYMBOLS))))]))
    write_json(os.path.join(ASSETS, 'models', 'item', 'taxiway_sign.json'), {
        'parent': f'{MOD}:block/taxiway_sign_0',
        'display': {'gui': {'rotation': [30, 205, 0], 'translation': [0, 1, 0], 'scale': [0.625] * 3}}})

    # Biruta: 3 modelos (calmo = caída 45°, moderado = 22,5°, forte = esticada). Aponta para o norte no modelo.
    segs = [([5.5, 22.5, 3], [10.5, 27.5, 7], '#orange'), ([6, 23, -1], [10, 27, 3], '#white'),
            ([6.5, 23.5, -5], [9.5, 26.5, -1], '#orange'), ([7, 24, -9], [9, 26, -5], '#white'),
            ([7.25, 24.25, -12], [8.75, 25.75, -9], '#orange')]
    display = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, -3, 0], 'scale': [0.38] * 3},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25] * 3},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, -3, 0], 'scale': [0.4] * 3},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 0, 0], 'scale': [0.3] * 3},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.3] * 3}}
    for strength, angle in ((0, -45), (1, -22.5), (2, 0)):
        elements = [el([6, 0, 6], [10, 1, 10], '#metal'), el([7, 1, 7], [9, 28, 9], '#pole'),
                    el([6.5, 28, 6.5], [9.5, 29, 9.5], '#metal')]
        for frm, to, tex in segs:
            rot = {'origin': [8, 25, 7], 'axis': 'x', 'angle': angle} if angle else None
            elements.append(el(frm, to, tex, rot=rot))
        model(f'windsock_{strength}', {
            'parent': 'minecraft:block/block', 'display': display,
            'textures': {'particle': t('metal_light'), 'metal': t('metal_dark'), 'pole': t('metal_light'),
                         'orange': t('windsock_orange'), 'white': t('windsock_white')},
            'elements': elements})
    blockstate('windsock', facing_variants(lambda strength: f'windsock_{strength}', [('strength', [0, 1, 2])]))
    item_model('windsock', f'{MOD}:block/windsock_2')

    model('traffic_cone', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('cone_orange'), 'o': t('cone_orange'), 'w': t('cone_white'), 'b': t('cone_base')},
        'elements': [el([2, 0, 2], [14, 1, 14], '#b'), el([4, 1, 4], [12, 4, 12], '#o'),
                     el([5, 4, 5], [11, 7, 11], '#w'), el([6, 7, 6], [10, 10, 10], '#o'),
                     el([6.75, 10, 6.75], [9.25, 12, 9.25], '#w'), el([7.25, 12, 7.25], [8.75, 13, 8.75], '#o')]})
    simple('traffic_cone')
    item_model('traffic_cone', f'{MOD}:block/traffic_cone')


# ---------------------------------------------------------------- estruturas (hangar, radar, bomba)
def slats(seed, base=(176, 179, 184)):
    img = noise(base, 4, seed)
    px = img.load()
    for y in range(16):
        for x in range(16):
            c = px[x, y]
            f = 0.72 if y % 4 == 3 else (1.12 if y % 4 == 0 else 1.0)
            px[x, y] = (clamp(c[0] * f), clamp(c[1] * f), clamp(c[2] * f), 255)
    return img


def gen_structure_textures():
    save('hangar_door', slats(40))
    bottom = slats(41)
    px = bottom.load()
    for y in range(12, 16):
        for x in range(16):
            px[x, y] = (232, 182, 20, 255) if ((x + y) // 2) % 2 == 0 else (28, 28, 30, 255)
    save('hangar_door_bottom', bottom)
    rolled = noise((150, 152, 158), 4, 42)
    px = rolled.load()
    for y in range(16):
        for x in range(16):
            if y % 2 == 1:
                c = px[x, y]
                px[x, y] = (clamp(c[0] * 0.7), clamp(c[1] * 0.7), clamp(c[2] * 0.7), 255)
    save('hangar_door_rolled', rolled)
    end = noise((70, 72, 76), 3, 43)
    px = end.load()
    for y in range(16):
        for x in range(16):
            r = math.hypot(x - 7.5, y - 7.5)
            if r > 7.6:
                continue
            ring = int(r) % 2 == 0
            px[x, y] = (150, 152, 158, 255) if ring else (95, 97, 102, 255)
    save('hangar_door_rolled_end', end)

    # Radar
    cab = noise((128, 134, 128), 4, 50)
    px = cab.load()
    for y in range(3, 12, 2):
        for x in range(3, 13):
            px[x, y] = (60, 64, 60, 255)
    save('radar_cabinet', cab)
    save('radar_top', noise((96, 100, 96), 3, 51))
    grid = noise((52, 56, 60), 3, 52)
    px = grid.load()
    for y in range(16):
        for x in range(16):
            if x % 3 == 0 or y % 3 == 0:
                px[x, y] = (150, 155, 160, 255)
    save('radar_grid', grid)

    # Bomba de combustível
    save('fuel_pump_body', noise((196, 40, 36), 5, 60))
    save('fuel_pump_top', noise((236, 236, 232), 4, 61))
    save('rubber', noise((26, 26, 28), 3, 62))
    for active in (0, 1):
        for fill in range(5):
            img = noise((196, 40, 36), 5, 63)
            px = img.load()
            for y in range(2, 7):               # visor
                for x in range(4, 12):
                    px[x, y] = (18, 24, 20, 255)
            if active:
                digits = ['0101101', '1110111', '0101101']  # "dígitos" acesos
                for i, row in enumerate(digits):
                    for j, ch in enumerate(row):
                        if ch == '1':
                            px[4 + j, 3 + i] = (80, 255, 110, 255)
                px[11, 3] = (255, 220, 60, 255)
            for x in range(4, 12):              # barra de nível
                lit = (x - 4) < fill * 2
                for y in (8, 9):
                    px[x, y] = (255, 168, 28, 255) if lit else (40, 30, 24, 255)
            for x in range(3, 13):              # faixa branca
                px[x, 11] = (236, 236, 232, 255)
            save(f'fuel_pump_front_{active}_{fill}', img)


def gen_structure_models():
    # Portão de hangar (modelo no eixo X: plano ao longo de X, fino em Z)
    door_tx = {'particle': t('hangar_door'), 'edge': t('metal_dark')}
    for name, front in (('hangar_door', 'hangar_door'), ('hangar_door_bottom', 'hangar_door_bottom')):
        model(name, {'parent': 'minecraft:block/block', 'textures': dict(door_tx, front=t(front)),
                     'elements': [el([0, 0, 6], [16, 16, 10], '#edge', faces={'north': '#front', 'south': '#front'})]})
    model('hangar_door_rolled', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('hangar_door'), 'roll': t('hangar_door_rolled'), 'end': t('hangar_door_rolled_end')},
        'elements': [el([0, 6, 3], [16, 16, 13], '#roll', faces={'east': '#end', 'west': '#end'})]})
    model('hangar_door_open', {'textures': {'particle': t('hangar_door')}, 'elements': []})
    variants = {}
    for axis, y in (('x', 0), ('z', 90)):
        for open_ in ('false', 'true'):
            for top in ('false', 'true'):
                for bottom in ('false', 'true'):
                    for powered in ('false', 'true'):
                        if open_ == 'true':
                            m = 'hangar_door_rolled' if top == 'true' else 'hangar_door_open'
                        else:
                            m = 'hangar_door_bottom' if bottom == 'true' else 'hangar_door'
                        v = {'model': f'{MOD}:block/{m}'}
                        if y:
                            v['y'] = y
                        variants[f'axis={axis},bottom={bottom},open={open_},powered={powered},top={top}'] = v
    blockstate('hangar_door', {'variants': variants})
    item_model('hangar_door', f'{MOD}:block/hangar_door_bottom')

    # Radar: base (modelo do bloco) + antena (modelo extra, girada pelo RadarRenderer)
    model('radar', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('radar_cabinet'), 'cab': t('radar_cabinet'), 'top': t('radar_top'),
                     'frame': t('metal_light'), 'dark': t('metal_dark')},
        'elements': [el([1, 0, 1], [15, 12, 15], '#cab', faces={'up': '#top', 'down': '#dark'}),
                     el([6, 12, 6], [10, 20, 10], '#frame'),
                     el([5, 20, 5], [11, 21, 11], '#dark')]})
    simple('radar')
    antenna = {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('metal_light'), 'frame': t('metal_light'), 'dark': t('metal_dark'),
                     'grid': t('radar_grid'), 'lamp': t('lens_red')},
        'elements': [
            el([6, 21, 6], [10, 24, 10], '#dark'),                              # cubo giratório
            el([7, 22, 7], [9, 23, 11], '#frame'),                              # braço de suporte
            el([-14, 24, 9], [30, 31, 10.5], '#frame', faces={'north': '#grid', 'south': '#grid'}),  # refletor
            el([-14, 31, 8.5], [30, 32, 11], '#frame'),                         # trilho superior
            el([-14, 23, 8.5], [30, 24, 11], '#frame'),                         # trilho inferior
            el([6, 25, 4], [10, 29, 9], '#dark'),                               # alimentador
            el([-15, 26, 9], [-14, 28, 10.5], '#lamp', glow=True),              # luzes das pontas
            el([30, 26, 9], [31, 28, 10.5], '#lamp', glow=True)]}
    model('radar_antenna', antenna)
    # Item: base + antena parada, reduzido para caber no inventário.
    item = dict(antenna)
    item['elements'] = model_elements_radar_item()
    item['textures'] = dict(antenna['textures'], cab=t('radar_cabinet'), top=t('radar_top'))
    item['display'] = {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, -2.5, 0], 'scale': [0.42] * 3},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 3, 0], 'scale': [0.25] * 3},
        'fixed': {'rotation': [0, 0, 0], 'translation': [0, -2, 0], 'scale': [0.45] * 3},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 0, 0], 'scale': [0.3] * 3},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 0, 0], 'scale': [0.3] * 3}}
    write_json(os.path.join(ASSETS, 'models', 'item', 'radar.json'), item)

    # Bomba de combustível (frente para o norte)
    model('fuel_pump_base', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('fuel_pump_body'), 'body': t('fuel_pump_body'), 'top': t('fuel_pump_top'),
                     'dark': t('metal_dark'), 'rubber': t('rubber')},
        'elements': [
            el([2, 0, 3], [14, 1, 13], '#dark'),
            el([3, 1, 4], [13, 15, 12], '#body', faces={'north': '#front', 'up': '#top'}),
            el([2.5, 15, 3.5], [13.5, 16, 12.5], '#top'),
            el([13, 7, 6], [14, 11, 10], '#rubber'),          # suporte do bico
            el([13.5, 9, 4.5], [15, 10, 6], '#rubber'),       # bico
            el([13, 1, 7], [14, 7, 8], '#rubber')]})          # mangueira
    for a_ in (0, 1):
        for f_ in range(5):
            model(f'fuel_pump_{a_}_{f_}', {'parent': f'{MOD}:block/fuel_pump_base',
                                           'textures': {'front': t(f'fuel_pump_front_{a_}_{f_}')}})
    blockstate('fuel_pump', facing_variants(
        lambda active, fill: f'fuel_pump_{1 if active == "true" else 0}_{fill}',
        [('active', ['false', 'true']), ('fill', list(range(5)))]))
    item_model('fuel_pump', f'{MOD}:block/fuel_pump_0_4')


def model_elements_radar_item():
    return [el([1, 0, 1], [15, 12, 15], '#cab', faces={'up': '#top', 'down': '#dark'}),
            el([6, 12, 6], [10, 20, 10], '#frame'),
            el([5, 20, 5], [11, 21, 11], '#dark'),
            el([6, 21, 6], [10, 24, 10], '#dark'),
            el([-14, 24, 9], [30, 31, 10.5], '#frame', faces={'north': '#grid', 'south': '#grid'}),
            el([-14, 31, 8.5], [30, 32, 11], '#frame'),
            el([-14, 23, 8.5], [30, 24, 11], '#frame'),
            el([6, 25, 4], [10, 29, 9], '#dark')]



# ---------------------------------------------------------------- hangar e heliponto
CORRUGATED = {'gray': (150, 154, 158), 'white': (218, 220, 218), 'olive': (96, 108, 70), 'rusty': (150, 154, 158)}
HELIPAD = (70, 90, 76)
EPOXY = (146, 150, 150)
HANGAR_BLOCKS = (['corrugated_metal_' + c for c in CORRUGATED] +
                 ['hangar_roof', 'hangar_roof_stairs', 'hangar_roof_slab', 'steel_beam',
                  'hangar_floor', 'hangar_floor_line', 'hazard_stripes', 'hangar_lamp',
                  'helipad_concrete', 'helipad_edge', 'helipad_corner', 'helipad_h_side', 'helipad_h_center',
                  'heliport_beacon'])
BLUEPRINTS = {'hangar': (36, 110, 190), 'small_hangar': (40, 128, 170), 'helipad': (34, 120, 120)}


def corrugated(base, seed, rust=False, horizontal=False):
    """Chapa ondulada: nervuras de 4 px (claro, médio, sombra, médio)."""
    img = noise(base, 4, seed)
    px = img.load()
    r = random.Random(seed)
    blotches = [(r.randrange(16), r.randrange(16), r.uniform(2, 4.5)) for _ in range(5)] if rust else []
    for y in range(16):
        for x in range(16):
            c = px[x, y]
            f = (1.16, 1.0, 0.74, 0.92)[(y if horizontal else x) % 4]
            c = [c[i] * f for i in range(3)]
            for bx, by, rad in blotches:
                d = math.hypot(x - bx, y - by)
                if d < rad:
                    k = 1 - d / rad
                    c = [c[0] * (1 - k) + 150 * k, c[1] * (1 - k) + 76 * k, c[2] * (1 - k) + 34 * k]
            if rust and (x * 7 + y * 3) % 11 == 0 and y > 9:          # escorrido de ferrugem
                c = [c[0] * 0.8 + 30, c[1] * 0.8 + 10, c[2] * 0.7]
            px[x, y] = tuple(clamp(v) for v in c) + (255,)
    return img


def painted_on(base_img, mask, color):
    img = base_img.copy()
    px = img.load()
    for y in range(16):
        for x in range(16):
            if mask(x, y):
                c = px[x, y]
                px[x, y] = tuple(clamp(color[i] + (c[i] - 128) * 0.12) for i in range(3)) + (255,)
    return img


def gen_hangar_textures():
    for i, (c, base) in enumerate(CORRUGATED.items()):
        save('corrugated_metal_' + c, corrugated(base, 700 + i, rust=c == 'rusty'))
    save('hangar_roof', corrugated((120, 126, 134), 710, horizontal=False))
    # Viga em I: lateral com as abas escuras nas bordas; topo mostra o perfil "I".
    side = noise((70, 84, 104), 3, 711)
    px = side.load()
    for y in range(16):
        for x in (0, 1, 14, 15):
            px[x, y] = (46, 56, 70, 255)
        if y % 8 == 3:
            for x in (5, 10):
                px[x, y] = (120, 128, 140, 255)                 # rebites
    save('steel_beam', side)
    end = noise((40, 42, 46), 2, 712)
    px = end.load()
    for y in range(16):
        for x in range(16):
            if y in (1, 2, 13, 14) and 1 <= x <= 14 or 7 <= x <= 8 and 1 <= y <= 14:
                px[x, y] = (84, 98, 118, 255)
    save('steel_beam_end', end)
    floor = noise(EPOXY, 2, 713)
    save('hangar_floor', floor)
    save('hangar_floor_line', painted_on(floor, lambda x, y: 6 <= x <= 9, YELLOW))
    hz = new_img()
    px = hz.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = (232, 182, 20, 255) if ((x + y) // 4) % 2 == 0 else (28, 28, 30, 255)
    save('hazard_stripes', hz)
    save('hangar_lamp_lens', lens((255, 244, 214)))
    # Heliponto: concreto esverdeado, borda e "H" brancos.
    pad = noise(HELIPAD, 4, 714, specks=0.05)
    save('helipad_concrete', pad)
    save('helipad_edge', painted_on(pad, lambda x, y: y <= 3, WHITE))
    save('helipad_corner', painted_on(pad, lambda x, y: y <= 3 or x <= 3, WHITE))
    save('helipad_h_side', painted_on(pad, lambda x, y: x >= 6, WHITE))
    save('helipad_h_center', painted_on(pad, lambda x, y: 5 <= y <= 10, WHITE))
    # Farol de heliponto: branco, verde e amarelo em sequência (padrão de heliponto).
    w, off, g, yl = lens((255, 255, 255)), lens((70, 74, 70), 0.9), lens((60, 255, 90)), lens((255, 210, 40))
    save('heliport_beacon', strip([w, off, g, yl]), {'frames': [
        {'index': 0, 'time': 3}, {'index': 1, 'time': 3}, {'index': 2, 'time': 3}, {'index': 1, 'time': 3},
        {'index': 3, 'time': 3}, {'index': 1, 'time': 25}]})


STAIRS_Y = {'east': 0, 'south': 90, 'west': 180, 'north': 270}


def stairs_blockstate(name, straight, inner, outer):
    variants = {}
    for facing, base in STAIRS_Y.items():
        for half in ('bottom', 'top'):
            for shape in ('straight', 'inner_left', 'inner_right', 'outer_left', 'outer_right'):
                m = straight if shape == 'straight' else inner if shape.startswith('inner') else outer
                y = base
                if half == 'bottom' and shape.endswith('left'):
                    y -= 90
                if half == 'top' and shape.endswith('right'):
                    y += 90
                v = {'model': f'{MOD}:block/{m}'}
                if half == 'top':
                    v['x'] = 180
                if y % 360:
                    v['y'] = y % 360
                if 'x' in v or 'y' in v:
                    v['uvlock'] = True
                variants[f'facing={facing},half={half},shape={shape}'] = v
    blockstate(name, {'variants': variants})


def gen_hangar_models():
    for n in ['corrugated_metal_' + c for c in CORRUGATED] + ['hangar_roof', 'hangar_floor', 'hazard_stripes',
                                                            'helipad_concrete']:
        model(n, {'parent': 'minecraft:block/cube_all', 'textures': {'all': t(n)}})
        simple(n)
        item_model(n, f'{MOD}:block/{n}')
    tx = {'bottom': t('hangar_roof'), 'top': t('hangar_roof'), 'side': t('hangar_roof')}
    for kind in ('stairs', 'inner_stairs', 'outer_stairs'):
        model('hangar_roof_' + kind, {'parent': f'minecraft:block/{kind}', 'textures': tx})
    stairs_blockstate('hangar_roof_stairs', 'hangar_roof_stairs', 'hangar_roof_inner_stairs', 'hangar_roof_outer_stairs')
    item_model('hangar_roof_stairs', f'{MOD}:block/hangar_roof_stairs')
    model('hangar_roof_slab', {'parent': 'minecraft:block/slab', 'textures': tx})
    model('hangar_roof_slab_top', {'parent': 'minecraft:block/slab_top', 'textures': tx})
    blockstate('hangar_roof_slab', {'variants': {
        'type=bottom': {'model': f'{MOD}:block/hangar_roof_slab'},
        'type=top': {'model': f'{MOD}:block/hangar_roof_slab_top'},
        'type=double': {'model': f'{MOD}:block/hangar_roof'}}})
    item_model('hangar_roof_slab', f'{MOD}:block/hangar_roof_slab')
    model('steel_beam', {'parent': 'minecraft:block/cube_column',
                         'textures': {'end': t('steel_beam_end'), 'side': t('steel_beam')}})
    blockstate('steel_beam', {'variants': {
        'axis=y': {'model': f'{MOD}:block/steel_beam'},
        'axis=z': {'model': f'{MOD}:block/steel_beam', 'x': 90},
        'axis=x': {'model': f'{MOD}:block/steel_beam', 'x': 90, 'y': 90}}})
    item_model('steel_beam', f'{MOD}:block/steel_beam')
    for n, side in (('hangar_floor_line', 'hangar_floor'), ('helipad_edge', 'helipad_concrete'),
                    ('helipad_corner', 'helipad_concrete'), ('helipad_h_side', 'helipad_concrete'),
                    ('helipad_h_center', 'helipad_concrete')):
        model(n, {'parent': 'minecraft:block/cube_bottom_top',
                  'textures': {'top': t(n), 'bottom': t(side), 'side': t(side), 'particle': t(side)}})
        blockstate(n, facing_variants(lambda n=n: n))
        item_model(n, f'{MOD}:block/{n}')
    model('hangar_lamp', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('metal_dark'), 'metal': t('metal_dark'), 'lens': t('hangar_lamp_lens')},
        'elements': [
            el([7.5, 12, 7.5], [8.5, 16, 8.5], '#metal'),
            el([4, 9, 4], [12, 12, 12], '#metal', faces={'down': '#lens'}),
            el([5, 8.5, 5], [11, 9, 11], '#lens', glow=True)]})
    simple('hangar_lamp')
    item_model('hangar_lamp', f'{MOD}:block/hangar_lamp')
    model('heliport_beacon', {
        'parent': 'minecraft:block/block',
        'textures': {'particle': t('metal_dark'), 'metal': t('metal_dark'), 'lens': t('heliport_beacon')},
        'elements': [
            el([4, 0, 4], [12, 3, 12], '#metal'),
            el([5, 3, 5], [11, 9, 11], '#lens', glow=True),
            el([6, 9, 6], [10, 10, 10], '#metal')]})
    simple('heliport_beacon')
    item_model('heliport_beacon', f'{MOD}:block/heliport_beacon')


# Luzes que acendem e apagam com a mão vazia (propriedade lit). Ícone maior no inventário: (escala, subida em px).
SWITCH_LIGHTS = {**{'edge_light_' + c: (1.1, 3) for c in LIGHT_COLORS},
                 'obstruction_light': (1.2, 4), 'rotating_beacon': (0.95, 2.5), 'heliport_beacon': (0.95, 2.5),
                 'hangar_lamp': (1.0, -4),
                 **{'obstruction_light_' + c: (1.2, 4) for c in OBSTRUCTION_COLORS}}


def dim_texture(name):
    """Versão apagada de uma lente: o 1º quadro escurecido e acinzentado, sem animação."""
    from PIL import Image
    src = Image.open(os.path.join(TEX, name + '.png')).convert('RGBA').crop((0, 0, 16, 16))
    px = src.load()
    for y in range(16):
        for x in range(16):
            r, g, b, a = px[x, y]
            gray = (r + g + b) / 3
            px[x, y] = (clamp(r * 0.22 + gray * 0.12 + 18), clamp(g * 0.22 + gray * 0.12 + 18),
                        clamp(b * 0.22 + gray * 0.12 + 20), a)
    save(name + '_off', src)
    return name + '_off'


def gen_light_switch_models():
    """Para cada luz: lente como 1º elemento (o Distant Horizons tira a cor da LOD do 1º elemento), ícone maior,
    modelo apagado (lente escura, sem brilho) e blockstate com lit=true/false."""
    for n, (scale, up) in SWITCH_LIGHTS.items():
        path = os.path.join(ASSETS, 'models', 'block', n + '.json')
        m = json.load(open(path, encoding='utf-8'))
        m['elements'].sort(key=lambda e: 0 if 'forge_data' in e else 1)
        m['display'] = {'gui': {'rotation': [30, 225, 0], 'translation': [0, up, 0], 'scale': [scale] * 3}}
        model(n, m)
        off = json.loads(json.dumps(m))
        off.pop('display')
        glow_vars = {f['texture'][1:] for e in m['elements'] if 'forge_data' in e
                     for f in e['faces'].values()} - {'metal', 'top', 'pole', 'particle'}
        for var in glow_vars:
            tex = m['textures'][var].split('/')[-1]
            off['textures'][var] = t(dim_texture(tex))
        for e in off['elements']:
            e.pop('forge_data', None)
        model(n + '_off', off)
        # Presa no chão, na parede ou no teto (como a vara do End). A luminária de hangar nasce pendurada no teto.
        rot = {'up': {}, 'down': {'x': 180}, 'north': {'x': 90}, 'east': {'x': 90, 'y': 90},
               'south': {'x': 90, 'y': 180}, 'west': {'x': 90, 'y': 270}}
        opp = {'up': 'down', 'down': 'up', 'north': 'south', 'south': 'north', 'east': 'west', 'west': 'east'}
        variants = {}
        for f in rot:
            r = rot[opp[f]] if n == 'hangar_lamp' else rot[f]
            for lit in ('true', 'false'):
                variants[f'facing={f},lit={lit}'] = dict({'model': f'{MOD}:block/{n}' + ('' if lit == 'true' else '_off')}, **r)
        blockstate(n, {'variants': variants})


def gen_blueprint_icons():
    """Plantas: papel azul enrolado com o desenho da construção em branco."""
    from PIL import Image
    folder = os.path.join(ASSETS, 'textures', 'item')
    os.makedirs(folder, exist_ok=True)
    for name, base in BLUEPRINTS.items():
        img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        px = img.load()
        r = random.Random(name)
        for y in range(2, 14):
            for x in range(1, 15):
                v = r.randint(-6, 6)
                px[x, y] = (clamp(base[0] + v), clamp(base[1] + v), clamp(base[2] + v), 255)
        for x in range(1, 15):                                     # rolos nas pontas
            px[x, 1] = px[x, 14] = (220, 214, 190, 255)
            px[x, 2] = px[x, 13] = (170, 164, 140, 255)
        line = (236, 242, 250, 255)
        if name == 'helipad':
            for y in range(4, 12):
                px[3, y] = px[12, y] = line
                px[6, y] = px[9, y] = line if y not in (4, 11) else px[6, y]
            for x in range(3, 13):
                px[x, 4] = px[x, 11] = line
            for x in range(6, 10):
                px[x, 8] = line
            for y in range(6, 11):
                px[6, y] = px[9, y] = line
        else:
            top = 5 if name == 'hangar' else 6
            for i in range(0, 5):                                  # telhado em duas águas
                px[7 - i, top - (0 if i < 2 else 0) + i // 2] = line
                px[8 + i, top + i // 2] = line
            for y in range(top + 2, 12):
                px[3, y] = px[12, y] = line
            for x in range(3, 13):
                px[x, 11] = line
            for y in range(top + 4, 12):                           # portão
                for x in (5, 10):
                    px[x, y] = line
            for x in range(5, 11):
                px[x, top + 4] = line
        img.save(os.path.join(folder, 'blueprint_' + name + '.png'))
        write_json(os.path.join(ASSETS, 'models', 'item', 'blueprint_' + name + '.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MOD}:item/blueprint_{name}'}})



# ---------------------------------------------------------------- AVGAS: destilador, galões e tela
COPPER = (186, 106, 62)


def gen_distiller_textures():
    r = random.Random(900)
    cu = noise(COPPER, 6, 901)
    px = cu.load()
    for y in range(16):
        for x in range(16):
            c = px[x, y]
            f = 0.78 if y in (0, 15) else (1.12 if y in (1,) else 1.0)
            if (x, y) in ((2, 2), (13, 2), (2, 13), (13, 13)):
                f = 1.35                                              # rebites
            px[x, y] = (clamp(c[0] * f), clamp(c[1] * f), clamp(c[2] * f), 255)
    save('distiller_copper', cu)
    col = cu.copy()
    px = col.load()
    for y in range(3, 13):                                            # visor de nível
        for x in range(6, 10):
            px[x, y] = (40, 40, 44, 255) if x in (6, 9) else ((70, 130, 230, 255) if y > 6 else (150, 190, 240, 255))
    for x in range(16):
        px[x, 4] = px[x, 11] = (120, 66, 38, 255) if not 6 <= x <= 9 else px[x, 4]
    save('distiller_column', col)
    base = noise((72, 62, 60), 5, 902)
    px = base.load()
    for y in range(16):
        for x in range(16):
            if y % 4 == 3 or (x + (y // 4) * 4) % 8 == 0:
                px[x, y] = (44, 40, 40, 255)                              # tijolo refratário
    save('distiller_base', base)
    for on in (0, 1):
        img = noise((34, 34, 36), 3, 903)
        px = img.load()
        for y in range(2, 14):
            for x in range(2, 14):
                grate = x % 3 == 1
                if grate:
                    px[x, y] = (24, 24, 26, 255)
                else:
                    glow = r.random()
                    px[x, y] = ((clamp(230 + glow * 25), clamp(110 + glow * 90), 30, 255) if on
                                else (clamp(60 + glow * 30), clamp(30 + glow * 10), 24, 255))
        save('distiller_firebox' + ('_on' if on else ''), img)
    drum = noise((44, 92, 170), 5, 904)
    px = drum.load()
    for y in range(16):
        for x in range(16):
            if y in (3, 12):
                px[x, y] = (30, 64, 124, 255)
            elif y in (4, 13):
                px[x, y] = (90, 140, 210, 255)
    save('avgas_drum', drum)


def gen_distiller_models():
    tx = {'particle': t('distiller_copper'), 'copper': t('distiller_copper'), 'column': t('distiller_column'),
          'base': t('distiller_base'), 'metal': t('metal_dark'), 'drum': t('avgas_drum')}
    for on in (False, True):
        name = 'distiller_on' if on else 'distiller'
        elements = [
            el([3, 0.5, 0], [13, 3.5, 0.5], '#fire', glow=on),                        # porta da fornalha
            el([0, 0, 0.5], [16, 4, 16], '#base'),
            el([2, 4, 2], [10, 12, 10], '#copper'),                                   # alambique
            el([3, 12, 3], [9, 14, 9], '#copper'),                                    # domo
            el([5, 14, 5], [7, 16, 7], '#metal'),                                     # saída de vapor
            el([7, 14.5, 5.5], [13.5, 15.5, 6.5], '#metal'),                          # pescoço de cisne
            el([11, 4, 4], [15, 14.5, 8], '#copper', faces={'north': '#column'}),     # coluna / condensador
            el([10.5, 4, 9.5], [15, 9, 14.5], '#drum'),                               # tambor de AVGAS
            el([12, 9, 11.5], [13.5, 10, 13], '#metal'),                              # bocal do tambor
        ]
        elements[6]['faces']['north']['uv'] = [6, 2, 10, 12.5]                     # visor inteiro na coluna
        model(name, {'parent': 'minecraft:block/block',
                     'textures': dict(tx, fire=t('distiller_firebox_on' if on else 'distiller_firebox')),
                     'elements': elements})
    blockstate('distiller', facing_variants(lambda lit: 'distiller_on' if lit == 'true' else 'distiller',
                                            [('lit', ['false', 'true'])]))
    item_model('distiller', f'{MOD}:block/distiller')


def gen_jerrycan_icons():
    from PIL import Image
    folder = os.path.join(ASSETS, 'textures', 'item')
    os.makedirs(folder, exist_ok=True)
    for name, body in (('jerrycan', (132, 138, 140)), ('avgas', (196, 42, 36))):
        img = Image.new('RGBA', (16, 16), (0, 0, 0, 0))
        px = img.load()
        r = random.Random(name)
        dark = tuple(clamp(c * 0.6) for c in body) + (255,)
        for y in range(3, 15):
            for x in range(3, 13):
                v = r.randint(-6, 6)
                edge = x in (3, 12) or y in (3, 14)
                c = dark if edge else tuple(clamp(body[i] + v) for i in range(3)) + (255,)
                px[x, y] = c
        for i in range(4, 12):                                         # "X" estampado
            for x in (i, 15 - i):
                if 4 <= x <= 11 and 4 <= i + 1 <= 13:
                    c = px[x, i + 1]
                    px[x, i + 1] = (clamp(c[0] * 0.8), clamp(c[1] * 0.8), clamp(c[2] * 0.8), 255)
        for x in range(4, 9):                                          # alça
            px[x, 1] = dark
        px[4, 2] = px[8, 2] = dark
        for y in range(0, 3):                                          # bico
            px[10, y] = px[11, y] = (60, 60, 62, 255)
        if name == 'avgas':                                            # faixa azul do 100LL
            for y in (8, 9, 10):
                for x in range(4, 12):
                    px[x, y] = (70, 130, 235, 255) if y != 10 else (40, 90, 190, 255)
            px[5, 9] = px[7, 9] = px[9, 9] = (230, 236, 250, 255)
        img.save(os.path.join(folder, name + '.png'))
        write_json(os.path.join(ASSETS, 'models', 'item', name + '.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MOD}:item/{name}'}})


def gen_pump_distiller_model():
    tx = {'particle': t('distiller_copper'), 'copper': t('distiller_copper'), 'column': t('distiller_column'),
          'base': t('distiller_base'), 'metal': t('metal_dark'), 'body': t('fuel_pump_body')}
    for on in (False, True):
        elements = [
            el([3, 0.5, 0], [13, 3.5, 0.5], '#fire', glow=on),
            el([0, 0, 0.5], [16, 4, 16], '#base'),
            el([1, 4, 2], [9, 12, 10], '#copper'),
            el([2, 12, 3], [8, 14, 9], '#copper'),
            el([4, 14, 5], [6, 16, 7], '#metal'),
            el([6, 14.5, 5.5], [12.5, 15.5, 6.5], '#metal'),
            el([10, 4, 4], [14, 14.5, 8], '#copper', faces={'north': '#column'}),
            el([10.5, 4, 9], [13.5, 7, 12], '#body'),                                # bombinha vermelha
            el([11, 7.5, 8], [13, 9.5, 16], '#metal'),                               # cano até a bomba (atrás)
            el([10.5, 7, 15], [13.5, 10, 16], '#metal'),                             # flange
        ]
        elements[6]['faces']['north']['uv'] = [6, 2, 10, 12.5]
        model('pump_distiller_on' if on else 'pump_distiller', {'parent': 'minecraft:block/block',
              'textures': dict(tx, fire=t('distiller_firebox_on' if on else 'distiller_firebox')), 'elements': elements})
    blockstate('pump_distiller', facing_variants(lambda lit: 'pump_distiller_on' if lit == 'true' else 'pump_distiller',
                                                 [('lit', ['false', 'true'])]))
    item_model('pump_distiller', f'{MOD}:block/pump_distiller')


def gen_pump_gui():
    """Tela da bomba 176×166: reservatório largo (26,16 80×54), entrada (134,17), saída (134,53).
    Peças: AVGAS (0,166) 80×54, marcas (80,166), ícone bombeando (176,0)."""
    from PIL import Image, ImageDraw
    src = Image.open(os.path.join(ASSETS, 'textures', 'gui', 'distiller.png'))
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    base = src.crop((0, 0, 176, 166))
    d = ImageDraw.Draw(base)
    d.rectangle([3, 3, 172, 78], fill=(198, 198, 198, 255))                  # limpa a metade de cima
    img.paste(base, (0, 0))
    d = ImageDraw.Draw(img)

    def slot(x, y):
        d.rectangle([x - 1, y - 1, x + 16, y + 16], fill=(139, 139, 139, 255))
        d.line([(x - 1, y - 1), (x + 15, y - 1)], fill=(55, 55, 55, 255))
        d.line([(x - 1, y - 1), (x - 1, y + 15)], fill=(55, 55, 55, 255))
        d.line([(x, y + 16), (x + 16, y + 16)], fill=(255, 255, 255, 255))
        d.line([(x + 16, y), (x + 16, y + 16)], fill=(255, 255, 255, 255))

    slot(134, 17)
    slot(134, 53)
    for y in range(37, 51):
        for x in range(140, 144):
            img.putpixel((x, y), (139, 139, 139, 255))
    for i in range(5):
        for x in range(138 + i, 146 - i):
            img.putpixel((x, 46 + i), (139, 139, 139, 255))
    d.rectangle([25, 15, 106, 70], fill=(55, 55, 55, 255))
    d.line([(25, 70), (106, 70)], fill=(255, 255, 255, 255)); d.line([(106, 15), (106, 70)], fill=(255, 255, 255, 255))
    d.rectangle([26, 16, 105, 69], fill=(30, 30, 34, 255))
    d.line([(107, 42), (130, 42)], fill=(90, 90, 90, 255)); d.line([(107, 43), (130, 43)], fill=(60, 60, 60, 255))  # cano
    r = random.Random(906)
    for y in range(54):
        for x in range(80):
            v = r.randint(-8, 8)
            shine = 26 if x in (3, 4, 5) else 0
            surf = 30 if y == 0 else 0
            img.putpixel((x, 166 + y), (clamp(50 + v + shine + surf), clamp(110 + v + shine + surf), clamp(225 + v), 255))
    for y in range(0, 54, 6):
        w = 8 if y % 18 == 0 else 4
        for x in range(w):
            img.putpixel((80 + x, 166 + y), (235, 235, 235, 210))
            img.putpixel((80 + 79 - x, 166 + y), (235, 235, 235, 210))
    for y in range(14):                                                          # gota azul = bombeando
        for x in range(14):
            cx, cy = x - 6.5, y - 8.5
            if (cy >= 0 and cx * cx + cy * cy <= 20) or (cy < 0 and abs(cx) <= (cy + 9) * 0.5):
                img.putpixel((176 + x, y), (90, 160, 255, 255) if x > 7 or y < 6 else (40, 100, 220, 255))
    img.save(os.path.join(ASSETS, 'textures', 'gui', 'fuel_pump.png'))


def gen_distiller_gui():
    """Tela 176×166 no estilo do vanilla + peças: chama (176,0), seta (176,14), AVGAS (200,0), marcas (216,0)."""
    from PIL import Image, ImageDraw
    img = Image.new('RGBA', (256, 256), (0, 0, 0, 0))
    d = ImageDraw.Draw(img)
    W, H = 176, 166
    d.rectangle([0, 0, W - 1, H - 1], fill=(198, 198, 198, 255))
    d.line([(1, 0), (W - 2, 0)], fill=(0, 0, 0, 255)); d.line([(1, H - 1), (W - 2, H - 1)], fill=(0, 0, 0, 255))
    d.line([(0, 1), (0, H - 2)], fill=(0, 0, 0, 255)); d.line([(W - 1, 1), (W - 1, H - 2)], fill=(0, 0, 0, 255))
    d.line([(1, 1), (W - 3, 1)], fill=(255, 255, 255, 255)); d.line([(1, 1), (1, H - 3)], fill=(255, 255, 255, 255))
    d.line([(2, H - 2), (W - 2, H - 2)], fill=(85, 85, 85, 255)); d.line([(W - 2, 2), (W - 2, H - 2)], fill=(85, 85, 85, 255))
    img.putpixel((0, 0), (0, 0, 0, 0)); img.putpixel((W - 1, 0), (0, 0, 0, 0))
    img.putpixel((0, H - 1), (0, 0, 0, 0)); img.putpixel((W - 1, H - 1), (0, 0, 0, 0))

    def slot(x, y):
        d.rectangle([x - 1, y - 1, x + 16, y + 16], fill=(139, 139, 139, 255))
        d.line([(x - 1, y - 1), (x + 15, y - 1)], fill=(55, 55, 55, 255))
        d.line([(x - 1, y - 1), (x - 1, y + 15)], fill=(55, 55, 55, 255))
        d.line([(x, y + 16), (x + 16, y + 16)], fill=(255, 255, 255, 255))
        d.line([(x + 16, y), (x + 16, y + 16)], fill=(255, 255, 255, 255))

    for x, y in ((44, 35), (125, 17), (125, 53)):
        slot(x, y)
    for row in range(3):
        for col in range(9):
            slot(8 + col * 18, 84 + row * 18)
    for col in range(9):
        slot(8 + col * 18, 142)

    def arrow(ox, oy, color, w=22):
        for x in range(w):
            for y in range(16):
                head = x >= 15
                inside = (5 <= y <= 10) if not head else abs(y - 7.5) <= (w - x) * 1.1
                if inside:
                    img.putpixel((ox + x, oy + y), color)

    arrow(63, 35, (139, 139, 139, 255))                                     # seta vazia
    arrow(176, 14, (255, 190, 60, 255))                                     # seta cheia (sprite)
    for y in range(37, 51):                                                 # seta galão vazio -> cheio
        for x in range(131, 135):
            img.putpixel((x, y), (139, 139, 139, 255))
    for i in range(5):
        for x in range(129 + i, 137 - i):
            img.putpixel((x, 46 + i), (139, 139, 139, 255))

    def flame(ox, oy, hot):
        for y in range(14):
            for x in range(14):
                cx = abs(x - 6.5)
                limit = (y + 1) * 0.55 if y < 9 else 5.5 - (y - 9) * 0.3
                if cx <= limit and y > 1:
                    if hot:
                        c = (255, clamp(80 + y * 12), 20, 255) if cx > limit - 2 else (255, 230, 120, 255)
                    else:
                        c = (139, 139, 139, 255)
                    img.putpixel((ox + x, oy + y), c)

    flame(45, 55, False)
    flame(176, 0, True)
    # tanque: moldura funda e fundo escuro
    d.rectangle([88, 15, 106, 71], fill=(55, 55, 55, 255))
    d.line([(88, 71), (106, 71)], fill=(255, 255, 255, 255)); d.line([(106, 15), (106, 71)], fill=(255, 255, 255, 255))
    d.rectangle([89, 16, 104, 69], fill=(30, 30, 34, 255))
    # AVGAS (azul, como o 100LL de verdade) e marcas de nível
    r = random.Random(905)
    for y in range(54):
        for x in range(16):
            v = r.randint(-10, 10)
            shine = 30 if x in (2, 3) else 0
            img.putpixel((200 + x, y), (clamp(50 + v + shine), clamp(110 + v + shine), clamp(225 + v), 255))
    for y in range(0, 54, 9):
        for x in range(0, 6 if y % 18 == 0 else 3):
            img.putpixel((216 + x, y), (230, 230, 230, 200))
    os.makedirs(os.path.join(ASSETS, 'textures', 'gui'), exist_ok=True)
    img.save(os.path.join(ASSETS, 'textures', 'gui', 'distiller.png'))


# ---------------------------------------------------------------- aeronaves
# Modelos em models/aircraft/ (carregados como modelos adicionais e desenhados pelo AircraftRenderer).
# Convenção: x e z centrados em 8, nariz para +z, 1 px do modelo = escala/16 bloco (escala em AircraftSpec).
def ac(name):
    return f'{MOD}:block/aircraft/{name}'


def stripe_tex(base, stripe, rows, seed, line=None):
    img = noise(base, 4, seed)
    px = img.load()
    for y in range(16):
        for x in range(16):
            if y in rows:
                px[x, y] = tuple(clamp(stripe[i] + (px[x, y][i] - base[i])) for i in range(3)) + (255,)
            elif line and y in line[0]:
                px[x, y] = line[1] + (255,)
    return img


def glass_tex():
    img = new_img()
    px = img.load()
    for i in range(16):
        for (x, y) in ((i, 0), (i, 15), (0, i), (15, i)):
            px[x, y] = (58, 62, 70, 255)
    for i in range(3, 9):
        px[i, 11 - i] = (205, 232, 245, 255)
        px[i + 3, 13 - i] = (170, 210, 235, 255)
    return img


def tire_tex():
    img = noise((34, 34, 36), 3, 61)
    px = img.load()
    for y in range(16):
        for x in range(16):
            if 5 <= x <= 10 and 5 <= y <= 10:
                px[x, y] = (150, 152, 158, 255) if (x in (5, 10) or y in (5, 10)) else (118, 120, 126, 255)
    return img


def deck_tex():
    img = noise((92, 95, 100), 4, 71)
    px = img.load()
    for y in range(16):
        for x in range(16):
            if (x + y * 3) % 6 == 0 and 2 <= x <= 13 and 2 <= y <= 13:
                px[x, y] = (128, 132, 138, 255)
            if x < 2 or y < 2 or x > 13 or y > 13:
                px[x, y] = (232, 182, 30, 255) if ((x + y) // 2) % 2 == 0 else (30, 30, 32, 255)
    return img


def gen_aircraft_textures():
    save('aircraft/plane_body', stripe_tex((232, 233, 230), (38, 92, 178), range(8, 11), 41, ((12,), (150, 152, 156))))
    save('aircraft/paint_white', noise((232, 233, 230), 4, 42))
    save('aircraft/paint_blue', noise((38, 92, 178), 5, 43))
    save('aircraft/paint_red', noise((196, 38, 34), 5, 44))
    save('aircraft/heli_body', stripe_tex((196, 38, 34), (236, 236, 232), range(9, 11), 45, ((12,), (40, 40, 44))))
    save('aircraft/metal_dark', noise((58, 60, 66), 5, 46, specks=0.05))
    save('aircraft/metal', noise((150, 153, 160), 6, 47, specks=0.05))
    save('aircraft/drone_body', stripe_tex((62, 64, 70), (232, 182, 30), range(7, 9), 48))
    save('aircraft/drone_deck', deck_tex())
    save('aircraft/blade', stripe_tex((40, 40, 44), (232, 182, 30), (0, 1, 14, 15), 49))
    save('aircraft/glass', glass_tex())
    save('aircraft/tire', tire_tex())
    lamp = new_img()
    lamp.paste((255, 244, 200, 255), (0, 0, 16, 16))
    save('aircraft/lamp', lamp)
    # Lentes das luzes de navegação: cor viva com miolo claro (vistas acesas em brilho máximo pelo renderer)
    for name, col, core in (('light_red', (235, 30, 26), (255, 170, 150)), ('light_green', (30, 220, 70), (190, 255, 200)),
                            ('light_white', (235, 236, 240), (255, 255, 255))):
        im = new_img()
        im.paste(col + (255,), (0, 0, 16, 16))
        im.paste(core + (255,), (5, 5, 11, 11))
        save(f'aircraft/{name}', im)


def ael(frm, to, tex, faces=None, rot=None, full_uv=False):
    e = el(frm, to, tex, faces=faces, rot=rot)
    for f in e['faces'].values():
        f.pop('cullface', None)
        if full_uv:
            f['uv'] = [0, 0, 16, 16]
    return e


def glass(frm, to):
    return ael(frm, to, '#glass', full_uv=True)


AIRCRAFT_TEXTURES = {k: ac(v) for k, v in {
    'body': 'plane_body', 'white': 'paint_white', 'blue': 'paint_blue', 'red': 'paint_red', 'heli': 'heli_body',
    'dark': 'metal_dark', 'metal': 'metal', 'drone': 'drone_body', 'deck': 'drone_deck', 'blade': 'blade',
    'glass': 'glass', 'tire': 'tire', 'lamp': 'lamp',
    'lred': 'light_red', 'lgreen': 'light_green', 'lwhite': 'light_white'}.items()}


def aircraft_model(name, elements, display=None):
    obj = {'textures': dict(AIRCRAFT_TEXTURES, particle=AIRCRAFT_TEXTURES['white']), 'elements': elements}
    if display:
        obj['display'] = display
    write_json(os.path.join(ASSETS, 'models', 'aircraft', name + '.json'), obj)


def plane_body():
    W = {'up': '#white', 'down': '#white'}
    return [
        ael([5, 3, -2], [11, 9, 22], '#body', faces=W),                       # fuselagem
        ael([5.5, 3.5, 22], [10.5, 8.5, 25], '#red'),                         # capô do motor
        ael([6, 4, -9], [10, 9, -2], '#body', faces=W),                       # cone da cauda
        ael([7, 6, -13], [9, 9, -9], '#white'),
        glass([5.5, 9, 11], [10.5, 12, 19]),                                  # canopi
        ael([5.5, 9, 10], [10.5, 10, 11], '#dark'),
        ael([-12, 3.5, 12], [28, 4.5, 18], '#white', faces={'up': '#white'}),  # asa
        ael([-14, 3.5, 12.5], [-12, 4.5, 17.5], '#red'),                      # pontas vermelhas
        ael([28, 3.5, 12.5], [30, 4.5, 17.5], '#red'),
        ael([-1, 7.5, -13], [17, 8.5, -9], '#white'),                         # estabilizador
        ael([7.5, 8.5, -13], [8.5, 16, -8], '#blue'),                         # deriva
        ael([7.5, 15, -13.5], [8.5, 16, -12.5], '#red'),
    ]


# Luzes (padrão de aviação; nariz em +z, então a esquerda do piloto é +x):
#   navegação: vermelha na ponta esquerda, verde na direita, branca na cauda (acesas com o motor ligado)
#   anticolisão (beacon): vermelha piscando em cima e embaixo da fuselagem
#   strobe: branca, flash duplo nas pontas das asas (só avião)
def light(cx, cy, cz, tex, size=1.0, w=None):
    hx = (w or size) / 2
    hs = size / 2
    return ael([cx - hx, cy - hs, cz - hs], [cx + hx, cy + hs, cz + hs], tex, full_uv=True)


LIGHTS = {
    'plane': {
        'nav': [light(30.5, 4, 15.5, '#lred'), light(-14.5, 4, 15.5, '#lgreen'), light(8, 7.5, -13.5, '#lwhite')],
        'beacon': [light(8, 16.5, -12.5, '#lred'), light(8, 2.5, 8, '#lred', w=1.5)],
        'strobe': [light(30.5, 4, 13.5, '#lwhite'), light(-14.5, 4, 13.5, '#lwhite')],
    },
    'helicopter': {
        'nav': [light(13.5, 9.5, -9.5, '#lred'), light(2.5, 9.5, -9.5, '#lgreen'), ael([7.5, 12, -16], [8.5, 13, -15.5], '#lwhite', full_uv=True)],  # -16 é o limite do formato
        'beacon': [light(8, 16.5, -13.25, '#lred'), light(8, 2.5, 10, '#lred', w=1.5)],
    },
    'drone': {   # motores dianteiros: vermelho (esq.) e verde (dir.); traseiros: branco
        'nav': [light(16.5, 5.5, 18.2, '#lred', 1.2), light(-0.5, 5.5, 18.2, '#lgreen', 1.2),
                light(16.5, 5.5, -2.2, '#lwhite', 1.2), light(-0.5, 5.5, -2.2, '#lwhite', 1.2)],
        'beacon': [light(8, 6.5, 2, '#lred', 1.0, w=1.5), light(8, 2.5, 8, '#lred', w=1.5)],
    },
}


def lights_of(kind):
    return [e for part in LIGHTS[kind].values() for e in part]


def plane_gear():
    return [
        ael([7.5, 1.5, 20], [8.5, 3, 21], '#dark'),                           # trem do nariz
        ael([7, 0, 19.5], [9, 2, 21.5], '#tire'),
        ael([1.5, 2, 14], [2.5, 3.5, 15], '#dark'),                           # trem principal
        ael([1, 0, 13.5], [3, 2.5, 15.5], '#tire'),
        ael([13.5, 2, 14], [14.5, 3.5, 15], '#dark'),
        ael([13, 0, 13.5], [15, 2.5, 15.5], '#tire'),
    ]


def plane_prop():                                                              # gira em torno de (8, 6) no eixo z
    return [ael([7, 5, 25], [9, 7, 26.5], '#dark'),
            ael([7.4, -1, 26], [8.6, 13, 26.8], '#blade')]


def heli_body():
    return [
        ael([2, 0, 0], [3, 1, 18], '#metal'), ael([13, 0, 0], [14, 1, 18], '#metal'),          # esquis
        ael([2.25, 0.5, 17.5], [2.75, 1.5, 19], '#metal'), ael([13.25, 0.5, 17.5], [13.75, 1.5, 19], '#metal'),
        ael([2, 1, 4], [3, 3, 5], '#dark'), ael([2, 1, 13], [3, 3, 14], '#dark'),
        ael([13, 1, 4], [14, 3, 5], '#dark'), ael([13, 1, 13], [14, 3, 14], '#dark'),
        ael([2, 3, 2], [14, 4, 17], '#heli', faces={'up': '#dark'}),                          # piso
        ael([2, 4, 2], [14, 15, 5], '#heli'),                                                 # parede traseira
        ael([2, 14, 5], [14, 15, 14], '#heli'),                                               # teto
        ael([2, 4, 5], [3, 7, 14], '#heli'), ael([13, 4, 5], [14, 7, 14], '#heli'),           # laterais baixas
        ael([2, 4, 14], [14, 6, 17], '#heli'),                                                # painel frontal
        glass([2, 6, 14], [14, 14, 17]),                                                      # parabrisa
        ael([4, 6, 13], [12, 7, 14], '#dark'),                                                # painel de instrumentos
        ael([6, 8, -14], [10, 11, 2], '#heli'),                                               # cauda
        ael([7, 11, -15.5], [9, 16, -11], '#heli'),                                           # deriva
        ael([3, 9, -11], [13, 10, -8], '#white'),                                             # estabilizador
        ael([6, 15, 7], [10, 16, 11], '#dark'),                                               # mastro
        ael([7, 16, 8], [9, 17.5, 10], '#metal'),
        ael([7.5, 5, -15], [8.5, 6, 2], '#dark'),                                             # antena/escapamento
    ]


def heli_rotor():                                                              # centro (8, *, 8), gira em y
    return [ael([7, 17.5, 7], [9, 18.5, 9], '#dark'),
            ael([-16, 17.75, 7.4], [32, 18.25, 8.6], '#blade'),
            ael([7.4, 17.75, -16], [8.6, 18.25, 32], '#blade')]


def heli_tail_rotor():                                                         # centro (*, 12, -13), gira em x
    return [ael([10, 11.5, -13.5], [10.5, 12.5, -12.5], '#dark'),
            ael([10.5, 9, -13.4], [11, 15, -12.6], '#blade'),
            ael([10.5, 11.6, -16], [11, 12.4, -10], '#blade')]


DRONE_MOTORS = [(8 + dx, 8 + dz) for dx in (-8.5, 8.5) for dz in (-8.5, 8.5)]


def drone_body():
    els = [
        ael([1, 5, 1], [15, 6, 15], '#drone', faces={'up': '#deck', 'down': '#dark'}),          # plataforma
        ael([4.5, 3, 4], [11.5, 5, 12], '#dark'),                                              # bateria
        ael([6.5, 3.5, 12], [9.5, 4.5, 12.5], '#lamp'),                                        # farol (frente)
        ael([5.5, 6, 5], [10.5, 6.75, 9.5], '#dark'),                                          # assento
        ael([5.5, 6, 4.25], [10.5, 9, 5], '#drone'),                                           # encosto
        ael([3, 0, 2], [4, 1, 14], '#metal'), ael([12, 0, 2], [13, 1, 14], '#metal'),          # pés
        ael([3, 1, 4], [4, 5, 5], '#metal'), ael([3, 1, 11], [4, 5, 12], '#metal'),
        ael([12, 1, 4], [13, 5, 5], '#metal'), ael([12, 1, 11], [13, 5, 12], '#metal'),
        ael([7, 4.5, -4], [9, 5.5, 20], '#dark', rot={'origin': [8, 5, 8], 'axis': 'y', 'angle': 45}),   # braços
        ael([7, 4.5, -4], [9, 5.5, 20], '#dark', rot={'origin': [8, 5, 8], 'axis': 'y', 'angle': -45}),
    ]
    for mx, mz in DRONE_MOTORS:
        els.append(ael([mx - 1.25, 4, mz - 1.25], [mx + 1.25, 7, mz + 1.25], '#drone'))
    return els


def drone_rotor(cx=8, cz=8):                                                   # centro (8, *, 8), gira em y
    return [ael([cx - 0.5, 7, cz - 0.5], [cx + 0.5, 7.5, cz + 0.5], '#dark'),
            ael([cx - 5.5, 7.1, cz - 0.6], [cx + 5.5, 7.4, cz + 0.6], '#blade')]


def item_display(scale, gui_y=0):
    return {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, gui_y, 0], 'scale': [scale] * 3},
        'ground': {'rotation': [0, 0, 0], 'translation': [0, 2, 0], 'scale': [scale * 0.8] * 3},
        'fixed': {'rotation': [0, 180, 0], 'translation': [0, 0, 0], 'scale': [scale * 1.4] * 3},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [scale * 0.7] * 3},
        'thirdperson_lefthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [scale * 0.7] * 3},
        'firstperson_righthand': {'rotation': [0, 135, 0], 'translation': [0, 2, 0], 'scale': [scale * 0.9] * 3},
        'firstperson_lefthand': {'rotation': [0, 135, 0], 'translation': [0, 2, 0], 'scale': [scale * 0.9] * 3},
    }


# Paletas de pintura (estilo GTA): cada aeronave colocada sai com uma aleatória. A 0 é a pintura original.
# Os nomes e as quantidades precisam bater com PlaneEntity/HelicopterEntity/DroneEntity.PALETTES.
PLANE_PALETTES = [  # (pt, en, base, faixa, deriva, capô/pontas)
    ('Clássico', 'Classic', (232, 233, 230), (38, 92, 178), (38, 92, 178), (196, 38, 34)),
    ('Corrida', 'Racer', (205, 40, 36), (238, 238, 234), (238, 238, 234), (30, 30, 32)),
    ('Esportivo', 'Sport', (236, 190, 40), (28, 28, 30), (28, 28, 30), (28, 28, 30)),
    ('Militar', 'Military', (92, 100, 62), (60, 66, 40), (60, 66, 40), (40, 40, 40)),
    ('Noturno', 'Midnight', (36, 38, 44), (200, 160, 60), (200, 160, 60), (200, 160, 60)),
    ('Céu', 'Sky', (150, 200, 235), (240, 240, 240), (30, 50, 110), (240, 240, 240)),
    ('Pôr do sol', 'Sunset', (232, 120, 36), (240, 240, 236), (52, 54, 60), (240, 240, 236)),
    ('Prata', 'Silver', (176, 180, 186), (180, 34, 34), (180, 34, 34), (180, 34, 34)),
]
HELI_PALETTES = [  # (pt, en, base, faixa)
    ('Resgate', 'Rescue', (196, 38, 34), (236, 236, 232)),
    ('Polícia', 'Police', (30, 50, 110), (236, 236, 232)),
    ('Imprensa', 'News', (236, 190, 40), (30, 30, 32)),
    ('Executivo', 'Executive', (30, 31, 36), (200, 160, 60)),
    ('Militar', 'Military', (92, 100, 62), (40, 42, 30)),
    ('Aeromédico', 'Air Ambulance', (236, 236, 232), (196, 38, 34)),
    ('Guarda costeira', 'Coast Guard', (232, 120, 36), (236, 236, 232)),
    ('Prata', 'Silver', (176, 180, 186), (30, 50, 110)),
]
DRONE_PALETTES = [  # (pt, en, base, faixa)
    ('Grafite', 'Graphite', (62, 64, 70), (232, 182, 30)),
    ('Branco', 'White', (225, 226, 222), (196, 38, 34)),
    ('Furtivo', 'Stealth', (30, 31, 34), (70, 200, 90)),
    ('Obra', 'Construction', (232, 120, 36), (30, 30, 32)),
    ('Azul', 'Blue', (40, 90, 170), (236, 236, 232)),
    ('Camuflado', 'Camo', (92, 100, 62), (170, 150, 100)),
]


def line_color(base):
    """Filete fino abaixo da faixa: escurece cores claras e clareia cores escuras."""
    lum = 0.3 * base[0] + 0.59 * base[1] + 0.11 * base[2]
    t, k = ((255, 255, 255), 0.35) if lum < 90 else ((0, 0, 0), 0.4)
    return tuple(clamp(base[i] + (t[i] - base[i]) * k) for i in range(3))


def gen_palette_textures():
    for n, (_, _, base, stripe, acc, acc2) in enumerate(PLANE_PALETTES):
        save(f'aircraft/plane_body_p{n}', stripe_tex(base, stripe, range(8, 11), 41, ((12,), line_color(base))))
        save(f'aircraft/plane_base_p{n}', noise(base, 4, 42))
        save(f'aircraft/plane_acc_p{n}', noise(acc, 5, 43))
        save(f'aircraft/plane_acc2_p{n}', noise(acc2, 5, 44))
    for n, (_, _, base, stripe) in enumerate(HELI_PALETTES):
        save(f'aircraft/heli_body_p{n}', stripe_tex(base, stripe, range(9, 11), 45, ((12,), line_color(base))))
        save(f'aircraft/heli_stripe_p{n}', noise(stripe, 4, 42))
    for n, (_, _, base, stripe) in enumerate(DRONE_PALETTES):
        save(f'aircraft/drone_body_p{n}', stripe_tex(base, stripe, range(7, 9), 48))


def palette_textures(kind, n):
    if kind == 'plane':
        return {'body': ac(f'plane_body_p{n}'), 'white': ac(f'plane_base_p{n}'), 'blue': ac(f'plane_acc_p{n}'),
                'red': ac(f'plane_acc2_p{n}'), 'particle': ac(f'plane_base_p{n}')}
    if kind == 'helicopter':
        return {'heli': ac(f'heli_body_p{n}'), 'white': ac(f'heli_stripe_p{n}'), 'particle': ac(f'heli_body_p{n}')}
    return {'drone': ac(f'drone_body_p{n}'), 'particle': ac(f'drone_body_p{n}')}


PALETTES = {'plane': PLANE_PALETTES, 'helicopter': HELI_PALETTES, 'drone': DRONE_PALETTES}


def gen_palette_models():
    """p0 = os modelos originais; p1.. = filhos que só trocam as texturas de pintura (mesmos elementos)."""
    for kind, pals in PALETTES.items():
        overrides = []
        for n in range(len(pals)):
            if n == 0:
                continue
            for part in ('body', 'item'):
                write_json(os.path.join(ASSETS, 'models', 'aircraft', f'{kind}_{part}_p{n}.json'),
                           {'parent': f'{MOD}:aircraft/{kind}_{part}', 'textures': palette_textures(kind, n)})
            overrides.append({'predicate': {f'{MOD}:palette': n}, 'model': f'{MOD}:aircraft/{kind}_item_p{n}'})
        write_json(os.path.join(ASSETS, 'models', 'item', kind + '.json'),
                   {'parent': f'{MOD}:aircraft/{kind}_item', 'overrides': overrides})


def parachute():
    """Velame em 5 gomos (vermelho/branco) curvado como um arco, e 4 linhas até os ombros (y 22 px = ombro, escala 1,6)."""
    els = []
    gomos = [(-8, 26.0, '#red'), (-2, 28.5, '#white'), (4, 29.5, '#red'), (12, 28.5, '#white'), (18, 26.0, '#red')]
    widths = [6, 6, 8, 6, 6]
    for (x0, y, tex), w in zip(gomos, widths):
        els.append(ael([x0, y, 1], [x0 + w, y + 1.2, 15], tex, full_uv=True))
        els.append(ael([x0, y - 0.6, 1], [x0 + w, y, 1.4], '#dark', full_uv=True))          # bainha da frente
        els.append(ael([x0, y - 0.6, 14.6], [x0 + w, y, 15], '#dark', full_uv=True))        # bainha de trás
    # Linhas: dos cantos do velame até o "arreio" nos ombros (x 5..11, y 13). 22,5° no eixo z, em pares espelhados.
    for z in (3, 13):
        els.append(ael([4.9, 13, z], [5.2, 26.5, z + 0.3], '#dark', full_uv=True, rot={'angle': 22.5, 'axis': 'z', 'origin': [5, 13, z]}))
        els.append(ael([10.8, 13, z], [11.1, 26.5, z + 0.3], '#dark', full_uv=True, rot={'angle': -22.5, 'axis': 'z', 'origin': [11, 13, z]}))
    # (Sem arreio: fica na altura dos olhos e, em primeira pessoa, tampava a tela inteira.)
    for e in els:
        e['shade'] = False                     # visto de baixo: sem o sombreamento das faces de baixo
    return els


def gen_aircraft_models():
    aircraft_model('parachute', parachute())
    aircraft_model('plane_body', plane_body())
    aircraft_model('plane_gear', plane_gear())
    aircraft_model('plane_propeller', plane_prop())
    aircraft_model('helicopter_body', heli_body())
    aircraft_model('helicopter_rotor', heli_rotor())
    aircraft_model('helicopter_tail_rotor', heli_tail_rotor())
    aircraft_model('drone_body', drone_body())
    aircraft_model('drone_rotor', drone_rotor())
    for kind, parts in LIGHTS.items():
        for part, els in parts.items():
            aircraft_model(f'{kind}_{part}', els)
    # Itens: o próprio modelo 3D, reduzido
    aircraft_model('plane_item', plane_body() + plane_gear() + plane_prop() + lights_of('plane'), item_display(0.34, 1))
    aircraft_model('helicopter_item', heli_body() + heli_rotor() + heli_tail_rotor() + lights_of('helicopter'), item_display(0.32, -1))
    aircraft_model('drone_item', drone_body() + lights_of('drone') + [e for mx, mz in DRONE_MOTORS for e in drone_rotor(mx, mz)],
                   item_display(0.42, 2))
    gen_palette_models()
    # Peças de crafting
    for n, tex in (('aircraft_engine', 'aircraft_engine'), ('propeller', 'propeller')):
        write_json(os.path.join(ASSETS, 'models', 'item', n + '.json'),
                   {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MOD}:item/{tex}'}})


def gen_part_icons():
    out = os.path.join(ASSETS, 'textures', 'item')
    os.makedirs(out, exist_ok=True)
    # Motor: bloco cinza com aletas e escapamento
    img = new_img()
    px = img.load()
    for y in range(3, 13):
        for x in range(2, 14):
            c = (96, 100, 108) if (y % 2 == 0) else (140, 144, 152)
            if x in (2, 13) or y in (3, 12):
                c = (52, 54, 60)
            px[x, y] = c + (255,)
    for x in range(13, 16):
        px[x, 7] = px[x, 8] = (60, 60, 64, 255)
    for y in range(5, 11):
        px[6, y] = px[9, y] = (196, 38, 34, 255)
    img.save(os.path.join(out, 'aircraft_engine.png'))
    # Hélice: duas pás em diagonal com cubo
    img = new_img()
    px = img.load()
    for i in range(2, 14):
        for w in (-1, 0, 1):
            x, y = i, 15 - i + w
            if 0 <= y < 16:
                px[x, y] = (110, 76, 44, 255) if w == 0 else (82, 56, 32, 255)
    for (x, y) in ((2, 13), (3, 12), (12, 3), (13, 2), (2, 12), (12, 2), (13, 3), (3, 13)):
        px[x, y] = (232, 182, 30, 255)
    for y in range(6, 10):
        for x in range(6, 10):
            px[x, y] = (58, 60, 66, 255)
    img.save(os.path.join(out, 'propeller.png'))


# ---------------------------------------------------------------- dados (loot, tags, receitas)
def all_block_names():
    names = ['asphalt', 'asphalt_worn', 'asphalt_slab', 'asphalt_worn_slab']
    names += LINE_MARKINGS + ['marking_number_' + g for g in GLYPHS] + [m + '_worn' for m in LINE_MARKINGS]
    names += ['edge_light_' + c for c in LIGHT_COLORS]
    names += ['approach_light', 'rotating_beacon', 'obstruction_light']
    names += ['obstruction_light_' + c for c in OBSTRUCTION_COLORS]
    names += ['taxiway_sign', 'windsock', 'traffic_cone']
    names += ['hangar_door', 'radar', 'fuel_pump']
    names += HANGAR_BLOCKS
    names += ['distiller', 'pump_distiller']
    return names


def gen_data():
    names = all_block_names()
    for n in names:
        entry = {'type': 'minecraft:item', 'name': f'{MOD}:{n}'}
        if n == 'fuel_pump':                                   # a bomba quebrada leva o AVGAS junto
            entry['functions'] = [{'function': 'minecraft:copy_nbt', 'source': 'block_entity',
                                   'ops': [{'source': 'TankMl', 'target': 'BlockEntityTag.TankMl', 'op': 'replace'}]}]
        if n.endswith('_slab'):
            entry['functions'] = [{'function': 'minecraft:set_count', 'count': 2, 'add': False,
                                   'conditions': [{'condition': 'minecraft:block_state_property', 'block': f'{MOD}:{n}',
                                                   'properties': {'type': 'double'}}]},
                                  {'function': 'minecraft:explosion_decay'}]
        write_json(os.path.join(DATA, 'loot_tables', 'blocks', n + '.json'), {
            'type': 'minecraft:block',
            'pools': [{'rolls': 1, 'bonus_rolls': 0, 'entries': [entry],
                       'conditions': [{'condition': 'minecraft:survives_explosion'}]}]})
    mc_tags = os.path.join(BASE, 'data', 'minecraft', 'tags', 'blocks')
    write_json(os.path.join(mc_tags, 'mineable', 'pickaxe.json'),
               {'replace': False, 'values': [f'{MOD}:{n}' for n in names if n != 'traffic_cone']})
    slabs = [f'{MOD}:asphalt_slab', f'{MOD}:asphalt_worn_slab', f'{MOD}:hangar_roof_slab']
    for kind in ('blocks', 'items'):
        tags = os.path.join(BASE, 'data', 'minecraft', 'tags', kind)
        write_json(os.path.join(tags, 'slabs.json'), {'replace': False, 'values': slabs})
        write_json(os.path.join(tags, 'stairs.json'), {'replace': False, 'values': [f'{MOD}:hangar_roof_stairs']})
    write_json(os.path.join(DATA, 'tags', 'items', 'obstruction_lights.json'),
               {'replace': False, 'values': [f'{MOD}:obstruction_light'] + [f'{MOD}:obstruction_light_{c}' for c in OBSTRUCTION_COLORS]})

    rec = os.path.join(DATA, 'recipes')
    if os.path.isdir(rec):
        shutil.rmtree(rec)

    def item(i):
        return {'tag': i[1:]} if i.startswith('#') else {'item': i if ':' in i else 'minecraft:' + i}

    def shaped(name, pattern, keys, result, count=1):
        write_json(os.path.join(rec, name + '.json'), {
            'type': 'minecraft:crafting_shaped', 'category': 'building', 'pattern': pattern,
            'key': {k: item(v) for k, v in keys.items()}, 'result': {'item': f'{MOD}:{result}', 'count': count}})

    def shapeless(name, ingredients, result, count=1):
        write_json(os.path.join(rec, name + '.json'), {
            'type': 'minecraft:crafting_shapeless', 'category': 'building',
            'ingredients': [item(i) for i in ingredients], 'result': {'item': f'{MOD}:{result}', 'count': count}})

    def cut(name, source, result, count=1):
        write_json(os.path.join(rec, name + '.json'), {
            'type': 'minecraft:stonecutting', 'ingredient': item(f'{MOD}:{source}'),
            'result': f'{MOD}:{result}', 'count': count})

    m = f'{MOD}:'
    shaped('asphalt', ['GGG', 'GCG', 'GGG'], {'G': 'gravel', 'C': '#minecraft:coals'}, 'asphalt', 8)
    shapeless('asphalt_worn', [m + 'asphalt', 'gravel'], 'asphalt_worn')
    shaped('asphalt_slab', ['AAA'], {'A': m + 'asphalt'}, 'asphalt_slab', 6)
    shaped('asphalt_worn_slab', ['AAA'], {'A': m + 'asphalt_worn'}, 'asphalt_worn_slab', 6)
    cut('asphalt_slab_from_cutting', 'asphalt', 'asphalt_slab', 2)
    cut('asphalt_worn_slab_from_cutting', 'asphalt_worn', 'asphalt_worn_slab', 2)
    shaped('marking_full_white', ['AAA', 'ADA', 'AAA'], {'A': m + 'asphalt', 'D': 'white_dye'}, 'marking_full_white', 8)
    shaped('marking_full_yellow', ['AAA', 'ADA', 'AAA'], {'A': m + 'asphalt', 'D': 'yellow_dye'}, 'marking_full_yellow', 8)
    for worn in ('', '_worn'):
        for mk in LINE_MARKINGS:
            if mk.startswith('marking_full'):
                continue
            src = ('marking_full_yellow' if mk in YELLOW_MARKINGS else 'marking_full_white') + worn
            cut(mk + worn, src, mk + worn)
    for g in GLYPHS:
        cut('marking_number_' + g, 'marking_full_white', 'marking_number_' + g)
    for mk in LINE_MARKINGS:
        shapeless(mk + '_worn_from_gravel', [m + mk, 'gravel'], mk + '_worn')
    for c in LIGHT_COLORS:
        shapeless('edge_light_' + c, ['iron_nugget', 'glass_pane', 'glowstone_dust', c + '_dye'], 'edge_light_' + c, 2)
    shapeless('approach_light', ['iron_ingot', 'glass_pane', 'glowstone_dust', 'redstone', 'white_dye'], 'approach_light', 2)
    shapeless('rotating_beacon', ['redstone_lamp', 'glass', 'iron_ingot', 'green_dye', 'white_dye'], 'rotating_beacon')
    shapeless('obstruction_light', ['iron_nugget', 'glass_pane', 'glowstone_dust', 'redstone', 'red_dye'], 'obstruction_light', 2)
    for c in OBSTRUCTION_COLORS:
        shapeless('obstruction_light_' + c, ['iron_nugget', 'glass_pane', 'glowstone_dust', 'redstone', c + '_dye'],
                  'obstruction_light_' + c, 2)
        # Tingir: luz de obstáculo de qualquer cor + corante
        shapeless('obstruction_light_' + c + '_dyeing', ['#aeroporto:obstruction_lights', c + '_dye'], 'obstruction_light_' + c)
    shapeless('obstruction_light_red_dyeing', ['#aeroporto:obstruction_lights', 'red_dye'], 'obstruction_light')
    shapeless('taxiway_sign', ['#minecraft:signs', 'black_dye', 'yellow_dye', 'iron_nugget'], 'taxiway_sign')
    shaped('windsock', ['IO', 'IW', 'I '], {'I': 'iron_bars', 'O': 'orange_wool', 'W': 'white_wool'}, 'windsock')
    shaped('traffic_cone', [' O ', 'OWO'], {'O': 'orange_terracotta', 'W': 'white_dye'}, 'traffic_cone', 4)
    shaped('hangar_door', ['III', 'III'], {'I': 'iron_ingot'}, 'hangar_door', 8)
    shaped('radar', ['ICI', 'IRI', 'III'], {'I': 'iron_ingot', 'C': 'compass', 'R': 'redstone'}, 'radar')
    shaped('fuel_pump', ['IGI', 'IHI', 'IBI'], {'I': 'iron_ingot', 'G': 'glass_pane', 'H': 'hopper', 'B': 'bucket'}, 'fuel_pump')
    # Hangar e heliponto
    shaped('corrugated_metal_gray', ['INI', 'INI'], {'I': 'iron_ingot', 'N': 'iron_nugget'}, 'corrugated_metal_gray', 8)
    for c, dye in (('white', 'white_dye'), ('olive', 'green_dye'), ('rusty', 'brown_dye')):
        shaped('corrugated_metal_' + c, ['MMM', 'MDM', 'MMM'], {'M': m + 'corrugated_metal_gray', 'D': dye},
               'corrugated_metal_' + c, 8)
    shaped('hangar_roof', ['NNN', 'III'], {'I': 'iron_ingot', 'N': 'iron_nugget'}, 'hangar_roof', 8)
    shaped('hangar_roof_stairs', ['R  ', 'RR ', 'RRR'], {'R': m + 'hangar_roof'}, 'hangar_roof_stairs', 4)
    shaped('hangar_roof_slab', ['RRR'], {'R': m + 'hangar_roof'}, 'hangar_roof_slab', 6)
    cut('hangar_roof_stairs_from_cutting', 'hangar_roof', 'hangar_roof_stairs')
    cut('hangar_roof_slab_from_cutting', 'hangar_roof', 'hangar_roof_slab', 2)
    shaped('steel_beam', ['I I', 'III', 'I I'], {'I': 'iron_ingot'}, 'steel_beam', 6)
    shaped('hangar_floor', ['SSS', 'SDS', 'SSS'], {'S': 'smooth_stone', 'D': 'gray_dye'}, 'hangar_floor', 8)
    shaped('hangar_floor_line', ['FFF', 'FDF', 'FFF'], {'F': m + 'hangar_floor', 'D': 'yellow_dye'}, 'hangar_floor_line', 8)
    shaped('hazard_stripes', ['YB', 'BY'], {'Y': 'yellow_concrete', 'B': 'black_concrete'}, 'hazard_stripes', 4)
    shaped('hangar_lamp', [' C ', 'IGI'], {'C': 'chain', 'I': 'iron_ingot', 'G': 'glowstone'}, 'hangar_lamp', 2)
    shaped('helipad_concrete', ['CCC', 'CDC', 'CCC'], {'C': 'gray_concrete', 'D': 'green_dye'}, 'helipad_concrete', 8)
    shaped('helipad_edge', ['CCC', 'CDC', 'CCC'], {'C': m + 'helipad_concrete', 'D': 'white_dye'}, 'helipad_edge', 8)
    for n in ('helipad_corner', 'helipad_h_side', 'helipad_h_center'):
        cut(n, 'helipad_edge', n)
        cut('helipad_edge_from_' + n, n, 'helipad_edge')
    shapeless('heliport_beacon', ['redstone_lamp', 'glass', 'iron_ingot', 'white_dye', 'green_dye', 'yellow_dye'],
              'heliport_beacon')
    # AVGAS
    shaped('jerrycan', ['II ', 'IRI', 'III'], {'I': 'iron_ingot', 'R': 'red_dye'}, 'jerrycan', 2)
    shaped('distiller', ['CGC', 'CBC', 'IFI'], {'C': 'copper_ingot', 'G': 'glass', 'B': 'bucket', 'I': 'iron_ingot',
                                                'F': 'blast_furnace'}, 'distiller')
    shaped('pump_distiller', ['C C', 'CDC', 'IHI'], {'C': 'copper_ingot', 'D': f'{MOD}:distiller', 'I': 'iron_ingot',
                                                     'H': 'hopper'}, 'pump_distiller')
    # Plantas: montam a construção inteira (o material já vai na receita).
    shaped('blueprint_hangar', ['IDI', 'BPB', 'ILI'], {'I': 'iron_block', 'D': m + 'hangar_door', 'B': 'blue_dye',
                                                       'P': 'paper', 'L': 'glowstone'}, 'blueprint_hangar')
    shaped('blueprint_small_hangar', ['IDI', 'BPB', 'ILI'], {'I': 'iron_ingot', 'D': m + 'hangar_door',
                                                             'B': 'blue_dye', 'P': 'paper', 'L': 'glowstone'},
           'blueprint_small_hangar')
    shaped('blueprint_helipad', ['GCG', 'BPB', 'GCG'], {'G': m + 'edge_light_green', 'C': 'green_concrete',
                                                        'B': 'blue_dye', 'P': 'paper'}, 'blueprint_helipad')
    # Aeronaves
    shaped('aircraft_engine', ['IPI', 'RFR', 'IPI'], {'I': 'iron_ingot', 'P': 'piston', 'R': 'redstone', 'F': 'furnace'},
           'aircraft_engine')
    shaped('propeller', [' P ', 'PIP', ' P '], {'P': '#minecraft:planks', 'I': 'iron_ingot'}, 'propeller')
    shaped('plane', ['WGW', 'IEI', 'WPW'], {'W': 'white_wool', 'G': 'glass', 'I': 'iron_ingot',
                                            'E': m + 'aircraft_engine', 'P': m + 'propeller'}, 'plane')
    shaped('helicopter', ['PPP', 'GEI', 'B B'], {'P': m + 'propeller', 'G': 'glass', 'E': m + 'aircraft_engine',
                                                 'I': 'iron_ingot', 'B': 'iron_bars'}, 'helicopter')
    shaped('drone', ['P P', 'IEI', 'P P'], {'P': m + 'propeller', 'I': 'iron_ingot', 'E': m + 'aircraft_engine'}, 'drone')


# ---------------------------------------------------------------- traduções
def gen_lang():
    pt, en = {'itemGroup.aeroporto': 'LCS Aeroporto'}, {'itemGroup.aeroporto': 'LCS Aeroporto'}

    def name(n, p, e):
        pt[f'block.{MOD}.{n}'] = p
        en[f'block.{MOD}.{n}'] = e

    name('asphalt', 'Asfalto de Pista', 'Runway Asphalt')
    name('asphalt_worn', 'Asfalto de Pista Desgastado', 'Worn Runway Asphalt')
    name('asphalt_slab', 'Laje de Asfalto de Pista', 'Runway Asphalt Slab')
    name('asphalt_worn_slab', 'Laje de Asfalto Desgastado', 'Worn Runway Asphalt Slab')
    marks = {
        'marking_center': ('Faixa Central da Pista', 'Faixa Central Desgastada', 'Runway Centerline'),
        'marking_edge': ('Faixa Lateral da Pista', 'Faixa Lateral Desgastada', 'Runway Edge Line'),
        'marking_threshold': ('Faixas de Cabeceira', 'Faixas de Cabeceira Desgastadas', 'Runway Threshold Bars'),
        'marking_arrow': ('Seta de Pista', 'Seta de Pista Desgastada', 'Runway Arrow'),
        'marking_full_white': ('Asfalto Pintado de Branco', 'Asfalto Branco Desgastado', 'White Painted Asphalt'),
        'marking_taxi': ('Linha de Taxiamento', 'Linha de Taxiamento Desgastada', 'Taxiway Centerline'),
        'marking_taxi_curve': ('Curva de Taxiamento', 'Curva de Taxiamento Desgastada', 'Taxiway Curve'),
        'marking_hold_short': ('Linha de Espera', 'Linha de Espera Desgastada', 'Holding Position Line'),
        'marking_full_yellow': ('Asfalto Pintado de Amarelo', 'Asfalto Amarelo Desgastado', 'Yellow Painted Asphalt'),
    }
    for k, (p, pw, e) in marks.items():
        name(k, p, e)
        name(k + '_worn', pw, 'Worn ' + e)
    for g in GLYPHS[:10]:
        name('marking_number_' + g, f'Número de Pista {g}', f'Runway Number {g}')
    name('marking_number_l', 'Letra de Pista L (Esquerda)', 'Runway Letter L (Left)')
    name('marking_number_r', 'Letra de Pista R (Direita)', 'Runway Letter R (Right)')
    name('marking_number_c', 'Letra de Pista C (Centro)', 'Runway Letter C (Center)')
    for c, (p, e) in {'white': ('Branca', 'White'), 'blue': ('Azul', 'Blue'), 'red': ('Vermelha', 'Red'),
                      'green': ('Verde', 'Green'), 'yellow': ('Amarela', 'Yellow')}.items():
        name('edge_light_' + c, f'Luz de Borda {p}', f'{e} Edge Light')
    name('approach_light', 'Luz de Aproximação Sequencial', 'Sequenced Approach Light')
    name('rotating_beacon', 'Farol Rotativo de Aeródromo', 'Rotating Aerodrome Beacon')
    name('obstruction_light', 'Luz de Obstáculo', 'Obstruction Light')
    for c, (_, p, e) in OBSTRUCTION_COLORS.items():
        name('obstruction_light_' + c, f'Luz de Obstáculo {p}', f'{e} Obstruction Light')
    name('taxiway_sign', 'Placa de Taxiway', 'Taxiway Sign')
    name('windsock', 'Biruta', 'Windsock')
    name('traffic_cone', 'Cone de Sinalização', 'Traffic Cone')
    name('hangar_door', 'Portão de Hangar', 'Hangar Door')
    name('radar', 'Radar de Aeródromo', 'Aerodrome Radar')
    name('fuel_pump', 'Bomba de Combustível', 'Fuel Pump')
    for c, (p, e) in {'gray': ('Cinza', 'Gray'), 'white': ('Branca', 'White'), 'olive': ('Verde-Oliva', 'Olive'),
                      'rusty': ('Enferrujada', 'Rusty')}.items():
        name('corrugated_metal_' + c, f'Chapa Ondulada {p}', f'{e} Corrugated Metal')
    name('hangar_roof', 'Telhado de Chapa', 'Metal Roofing')
    name('hangar_roof_stairs', 'Escada de Telhado de Chapa', 'Metal Roofing Stairs')
    name('hangar_roof_slab', 'Laje de Telhado de Chapa', 'Metal Roofing Slab')
    name('steel_beam', 'Viga de Aço', 'Steel I-Beam')
    name('hangar_floor', 'Piso de Hangar', 'Hangar Floor')
    name('hangar_floor_line', 'Piso de Hangar com Faixa Amarela', 'Hangar Floor with Yellow Line')
    name('hazard_stripes', 'Faixa Zebrada', 'Hazard Stripes')
    name('hangar_lamp', 'Luminária de Hangar', 'Hangar Lamp')
    name('helipad_concrete', 'Piso de Heliponto', 'Helipad Concrete')
    name('helipad_edge', 'Borda de Heliponto', 'Helipad Edge')
    name('helipad_corner', 'Canto de Heliponto', 'Helipad Corner')
    name('helipad_h_side', 'Lateral do H de Heliponto', 'Helipad H Side')
    name('helipad_h_center', 'Centro do H de Heliponto', 'Helipad H Center')
    name('heliport_beacon', 'Farol de Heliponto', 'Heliport Beacon')
    name('distiller', 'Destilador de AVGAS', 'AVGAS Distiller')
    name('pump_distiller', 'Destilador Acoplado', 'Pump Distiller')
    pt[f'item.{MOD}.jerrycan'], en[f'item.{MOD}.jerrycan'] = 'Galão Vazio', 'Empty Jerry Can'
    pt[f'item.{MOD}.avgas'], en[f'item.{MOD}.avgas'] = 'Galão de AVGAS', 'AVGAS Jerry Can'
    pt.update({
        'container.aeroporto.distiller': 'Destilador de AVGAS',
        'aeroporto.distiller.tank': 'AVGAS: %s de %s L',
        'aeroporto.distiller.tip1': 'Destila carvão, lava, blaze, madeira... em AVGAS (5 carvões = 1 galão).',
        'aeroporto.distiller.tip2': 'Ponha galões vazios para encher (20 L cada); tanque interno de 60 L.',
        'aeroporto.distiller.tip3': 'Funil: em cima a matéria-prima, dos lados os galões; embaixo saem os cheios.',
        'aeroporto.avgas.tip1': 'Gasolina de aviação (20 L). Abastece as aeronaves e o galão vazio volta.',
        'aeroporto.avgas.tip2': 'Também vale nos aviões do Immersive Aircraft e na fornalha.',
        'aeroporto.aircraft.needs_avgas': 'Esta aeronave só voa com Galão de AVGAS (feito no Destilador).',
    })
    en.update({
        'container.aeroporto.distiller': 'AVGAS Distiller',
        'aeroporto.distiller.tank': 'AVGAS: %s of %s L',
        'aeroporto.distiller.tip1': 'Distills coal, lava, blaze, wood... into AVGAS (5 coal = 1 jerry can).',
        'aeroporto.distiller.tip2': 'Put empty jerry cans in to fill (20 L each); 60 L internal tank.',
        'aeroporto.distiller.tip3': 'Hoppers: raw fuel on top, jerry cans on the sides; full cans come out below.',
        'aeroporto.avgas.tip1': 'Aviation gasoline (20 L). Refuels aircraft and gives the empty can back.',
        'aeroporto.avgas.tip2': 'Also works in Immersive Aircraft planes and in furnaces.',
        'aeroporto.aircraft.needs_avgas': 'This aircraft only flies on AVGAS jerry cans (made in the Distiller).',
    })
    bp = {'hangar': ('Planta de Hangar (Avião)', 'Hangar Blueprint (Plane)',
                     'Cabe o avião (asa de 7 blocos).', 'Fits the plane (7-block wingspan).'),
          'small_hangar': ('Planta de Hangar Pequeno', 'Small Hangar Blueprint',
                           'Cabe o helicóptero ou o drone.', 'Fits the helicopter or the drone.'),
          'helipad': ('Planta de Heliponto', 'Helipad Blueprint',
                      'Área de pouso 9×9 com H, luzes verdes e farol.', '9×9 landing area with H, green lights and beacon.')}
    for k, (p, e, fp, fe) in bp.items():
        pt[f'item.{MOD}.blueprint_{k}'], en[f'item.{MOD}.blueprint_{k}'] = p, e
        pt[f'aeroporto.blueprint.{k}.fits'], en[f'aeroporto.blueprint.{k}.fits'] = fp, fe
    pt.update({
        'aeroporto.blueprint.size': 'Ocupa %s de largura × %s de fundo × %s de altura.',
        'aeroporto.blueprint.tip1': 'Clique no chão: monta à sua frente, com a entrada virada para você.',
        'aeroporto.blueprint.tip2': 'Segurando, o contorno aparece no chão (amarelo = entrada).',
        'aeroporto.blueprint.tip3': 'Precisa do espaço livre; grama, flores e folhas saem sozinhas.',
        'aeroporto.blueprint.blocked': '%s bloco(s) no caminho, marcados com partículas (o primeiro em %s, %s, %s).',
        'aeroporto.blueprint.built': 'Construção montada!',
        'aeroporto.light.tip': 'Mão vazia: acende e apaga.',
    })
    en.update({
        'aeroporto.blueprint.size': 'Takes %s wide × %s deep × %s high.',
        'aeroporto.blueprint.tip1': 'Click the ground: builds in front of you, entrance facing you.',
        'aeroporto.blueprint.tip2': 'While held, the outline shows on the ground (yellow = entrance).',
        'aeroporto.blueprint.tip3': 'Needs clear space; grass, flowers and leaves are removed.',
        'aeroporto.blueprint.blocked': '%s block(s) in the way, marked with particles (first at %s, %s, %s).',
        'aeroporto.blueprint.built': 'Built!',
        'aeroporto.light.tip': 'Empty hand: switches it on and off.',
    })

    for n, p_, e in (('plane', 'Avião Monomotor', 'Single-Engine Plane'), ('helicopter', 'Helicóptero', 'Helicopter'),
                     ('drone', 'Drone de Carga', 'Cargo Drone')):
        pt[f'item.{MOD}.{n}'] = pt[f'entity.{MOD}.{n}'] = p_
        en[f'item.{MOD}.{n}'] = en[f'entity.{MOD}.{n}'] = e
    for kind, pals in PALETTES.items():
        for n, pal in enumerate(pals):
            pt[f'aeroporto.palette.{kind}.{n}'], en[f'aeroporto.palette.{kind}.{n}'] = pal[0], pal[1]
    pt['aeroporto.aircraft.palette'], en['aeroporto.aircraft.palette'] = 'Pintura: %s', 'Paint: %s'
    pt['aeroporto.aircraft.palette_random'] = 'Pintura: aleatória (sorteada ao colocar)'
    en['aeroporto.aircraft.palette_random'] = 'Paint: random (rolled when placed)'
    pt[f'item.{MOD}.aircraft_engine'], en[f'item.{MOD}.aircraft_engine'] = 'Motor de Aeronave', 'Aircraft Engine'
    pt[f'item.{MOD}.propeller'], en[f'item.{MOD}.propeller'] = 'Hélice', 'Propeller'
    keys = {'pitch_up': ('Nariz para cima / inclinar para trás', 'Nose up / tilt back'),
            'pitch_down': ('Nariz para baixo / inclinar para frente', 'Nose down / tilt forward'),
            'roll_left': ('Rolar / inclinar à esquerda', 'Roll / tilt left'),
            'roll_right': ('Rolar / inclinar à direita', 'Roll / tilt right'),
            'gear': ('Trem de pouso', 'Landing gear'),
            'help': ('Mostrar/esconder ajuda de controles', 'Show/hide controls help'),
            'look_back': ('Olhar para trás (segurar)', 'Look back (hold)')}
    pt['key.categories.aeroporto'], en['key.categories.aeroporto'] = 'LCS Aeroporto: aeronaves', 'LCS Aeroporto: aircraft'
    for k, (p_, e) in keys.items():
        pt[f'key.{MOD}.{k}'], en[f'key.{MOD}.{k}'] = p_, e
    pt.update({
        'aeroporto.aircraft.tip_place': 'Clique no chão para colocar; clique na aeronave para embarcar (agachar desembarca).',
        'aeroporto.aircraft.tip_fuel': 'Abasteça com Galão de AVGAS na mão (Shift: todos) ou na bomba.',
        'aeroporto.aircraft.tip_repair': 'Barra de ferro conserta. Bater nela desmonta de volta em item (com o dano e o combustível).',
        'aeroporto.aircraft.condition': 'Estrutura: %s%% · Combustível: %s%%',
        'aeroporto.aircraft.no_space': 'Sem espaço para a aeronave aqui.',
        'aeroporto.hud.speed': '%s km/h',
        'aeroporto.hud.altitude': 'Alt %s',
        'aeroporto.hud.throttle': 'Potência',
        'aeroporto.hud.rotor': 'Rotor',
        'aeroporto.hud.fuel': 'Combustível',
        'aeroporto.hud.health': 'Estrutura',
        'aeroporto.hud.gear_down': 'Trem baixado',
        'aeroporto.hud.gear_up': 'Trem recolhido',
        'aeroporto.hud.stall': 'ESTOL!',
        'aeroporto.hud.overspeed': 'OVERSPEED!',
        'aeroporto.hud.waiting_terrain': 'Aguardando o terreno à frente carregar…',
        'aeroporto.hud.vertical': 'Vertical %s m/s',
        'aeroporto.hud.no_fuel': 'Sem combustível!',
        'aeroporto.help.title': 'Controles',
        'aeroporto.help.plane.faster': 'Mais rápido',
        'aeroporto.help.plane.slower': 'Mais devagar (no chão: ré)',
        'aeroporto.help.plane.turn': 'Virar ← →',
        'aeroporto.help.plane.up': 'Subir ↑ (bico para cima)',
        'aeroporto.help.plane.down': 'Descer ↓ (bico para baixo)',
        'aeroporto.help.plane.roll': 'Inclinar as asas ← →',
        'aeroporto.help.plane.gear': 'Rodas (trem de pouso)',
        'aeroporto.help.rotor.up': 'Subir ↑',
        'aeroporto.help.rotor.down': 'Descer ↓',
        'aeroporto.help.rotor.turn': 'Girar ← →',
        'aeroporto.help.rotor.forward': 'Ir para frente',
        'aeroporto.help.rotor.back': 'Ir para trás',
        'aeroporto.help.rotor.sideways': 'Ir para os lados ← →',
        'aeroporto.help.exit': 'Sair da aeronave',
        'aeroporto.help.plane.exit': 'Sair (no ar: paraquedas!)',
        'aeroporto.parachute.open': 'Paraquedas aberto! W: planar mais rápido · S: frear a queda',
        'entity.aeroporto.parachute': 'Paraquedas',
        'aeroporto.help.keypad': 'Teclas azuis = teclado numérico',
        'aeroporto.help.hide': '%s esconde esta ajuda',
        'aeroporto.help.pin': '%s deixa esta ajuda fixa',
        'aeroporto.help.look_back': 'Olhar para trás (segurar)',
        'aeroporto.help.show': '%s: ver controles',
    })
    en.update({
        'aeroporto.aircraft.tip_place': 'Click the ground to place; click the aircraft to board.',
        'aeroporto.aircraft.tip_fuel': 'Refuel with AVGAS jerry cans in hand (Shift: all) or at the fuel pump.',
        'aeroporto.aircraft.tip_repair': 'Iron ingots repair it. Hitting it takes it back as an item (damage and fuel kept).',
        'aeroporto.aircraft.condition': 'Structure: %s%% · Fuel: %s%%',
        'aeroporto.aircraft.no_space': 'Not enough room for the aircraft here.',
        'aeroporto.hud.speed': '%s km/h',
        'aeroporto.hud.altitude': 'Alt %s',
        'aeroporto.hud.throttle': 'Throttle',
        'aeroporto.hud.rotor': 'Rotor',
        'aeroporto.hud.fuel': 'Fuel',
        'aeroporto.hud.health': 'Structure',
        'aeroporto.hud.gear_down': 'Gear down',
        'aeroporto.hud.gear_up': 'Gear up',
        'aeroporto.hud.stall': 'STALL!',
        'aeroporto.hud.overspeed': 'OVERSPEED!',
        'aeroporto.hud.waiting_terrain': 'Waiting for the terrain ahead to load…',
        'aeroporto.hud.vertical': 'Vertical %s m/s',
        'aeroporto.hud.no_fuel': 'Out of fuel!',
        'aeroporto.help.title': 'Controls',
        'aeroporto.help.plane.faster': 'Faster',
        'aeroporto.help.plane.slower': 'Slower (on ground: reverse)',
        'aeroporto.help.plane.turn': 'Turn ← →',
        'aeroporto.help.plane.up': 'Climb ↑ (nose up)',
        'aeroporto.help.plane.down': 'Dive ↓ (nose down)',
        'aeroporto.help.plane.roll': 'Bank the wings ← →',
        'aeroporto.help.plane.gear': 'Wheels (landing gear)',
        'aeroporto.help.rotor.up': 'Go up ↑',
        'aeroporto.help.rotor.down': 'Go down ↓',
        'aeroporto.help.rotor.turn': 'Spin ← →',
        'aeroporto.help.rotor.forward': 'Go forward',
        'aeroporto.help.rotor.back': 'Go back',
        'aeroporto.help.rotor.sideways': 'Go sideways ← →',
        'aeroporto.help.exit': 'Leave the aircraft',
        'aeroporto.help.plane.exit': 'Leave (in the air: parachute!)',
        'aeroporto.parachute.open': 'Parachute open! W: glide faster · S: slow the fall',
        'entity.aeroporto.parachute': 'Parachute',
        'aeroporto.help.keypad': 'Blue keys = numeric keypad',
        'aeroporto.help.hide': '%s hides this help',
        'aeroporto.help.pin': '%s keeps this help on screen',
        'aeroporto.help.look_back': 'Look back (hold)',
        'aeroporto.help.show': '%s: show controls',
    })
    pt.update({
        'aeroporto.approach_light.phase': 'Fase da sequência: %s de %s',
        'aeroporto.approach_light.tip1': 'Coloque em fila: a sequência corre para onde você olha.',
        'aeroporto.approach_light.tip2': 'Mão vazia: ajusta a fase (Shift volta).',
        'aeroporto.taxiway_sign.tip': 'Mão vazia: troca o símbolo (Shift volta).',
        'aeroporto.windsock.tip': 'Aponta para onde o vento sopra; muda com o tempo e com a chuva.',
        'aeroporto.hangar_door.tip1': 'Painéis no mesmo plano formam um só portão, do tamanho que quiser.',
        'aeroporto.hangar_door.tip2': 'Clique ou redstone: enrola para cima; a fileira do topo vira o rolo.',
        'aeroporto.radar.tip': 'A antena gira acima do bloco: deixe 1 bloco livre em cima e ao redor.',
        'aeroporto.fuel_pump.tip1': 'Reservatório de 1000 L de AVGAS; enche com Destilador Acoplado ou galões.',
        'aeroporto.fuel_pump.tip2': 'Abastece aeronaves num raio de 6 blocos e enche galões vazios.',
        'aeroporto.fuel_pump.stored': 'AVGAS guardado: %s L',
        'aeroporto.fuel_pump.liters': '%s / %s L',
        'aeroporto.pump_distiller.tip1': 'Destilador 2x mais rápido que manda o AVGAS direto para a bomba encostada.',
        'aeroporto.pump_distiller.tip2': 'Coloque ao lado da Bomba de Combustível e alimente com carvão, lava, blaze...',
        'container.aeroporto.fuel_pump': 'Bomba de Combustível',
    })
    en.update({
        'aeroporto.approach_light.phase': 'Sequence phase: %s of %s',
        'aeroporto.approach_light.tip1': 'Place in a row: the sequence runs the way you face.',
        'aeroporto.approach_light.tip2': 'Empty hand: adjust phase (Shift goes back).',
        'aeroporto.taxiway_sign.tip': 'Empty hand: change symbol (Shift goes back).',
        'aeroporto.windsock.tip': 'Points where the wind blows; changes over time and with rain.',
        'aeroporto.hangar_door.tip1': 'Panels in the same plane form one door, any size you want.',
        'aeroporto.hangar_door.tip2': 'Click or redstone: rolls up; the top row becomes the roll.',
        'aeroporto.radar.tip': 'The antenna spins above the block: keep 1 block clear above and around.',
        'aeroporto.fuel_pump.tip1': '1000 L AVGAS tank; filled by a Pump Distiller or jerry cans.',
        'aeroporto.fuel_pump.tip2': 'Refuels aircraft within 6 blocks and fills empty jerry cans.',
        'aeroporto.fuel_pump.stored': 'Stored AVGAS: %s L',
        'aeroporto.fuel_pump.liters': '%s / %s L',
        'aeroporto.pump_distiller.tip1': '2x faster distiller that sends AVGAS straight into the touching pump.',
        'aeroporto.pump_distiller.tip2': 'Place next to a Fuel Pump and feed it coal, lava, blaze...',
        'container.aeroporto.fuel_pump': 'Fuel Pump',
    })
    sounds = {'plane_engine': ('Motor de avião', 'Plane engine'),
              'helicopter_start': ('Helicóptero dando partida', 'Helicopter starting up'),
              'helicopter_rotor': ('Rotor de helicóptero', 'Helicopter rotor'),
              'helicopter_stop': ('Rotor de helicóptero desligando', 'Helicopter rotor winding down'),
              'drone_rotor': ('Hélices de drone', 'Drone propellers'),
              'stall_warning': ('Alarme de estol', 'Stall warning'),
              'overspeed_warning': ('Alarme de excesso de velocidade', 'Overspeed warning')}
    for k, (p_, e) in sounds.items():
        pt[f'subtitles.{MOD}.{k}'], en[f'subtitles.{MOD}.{k}'] = p_, e
    # Os .ogg ficam em assets/aeroporto/sounds/ (feitos por tools/make_sound_loops.py; este script não os apaga).
    write_json(os.path.join(ASSETS, 'sounds.json'), {
        k: {'subtitle': f'subtitles.{MOD}.{k}', 'sounds': [{'name': f'{MOD}:{k}', 'stream': False}]} for k in sounds})
    write_json(os.path.join(ASSETS, 'lang', 'pt_br.json'), pt)
    write_json(os.path.join(ASSETS, 'lang', 'en_us.json'), en)


if __name__ == '__main__':
    for sub in ('textures', 'models', 'blockstates'):
        p = os.path.join(ASSETS, sub)
        if os.path.isdir(p):
            shutil.rmtree(p)
    gen_runway_textures()
    gen_light_textures()
    gen_sign_textures()
    gen_runway_models()
    gen_light_models()
    gen_sign_models()
    gen_structure_textures()
    gen_structure_models()
    gen_hangar_textures()
    gen_hangar_models()
    gen_light_switch_models()
    gen_distiller_textures()
    gen_distiller_models()
    gen_jerrycan_icons()
    gen_distiller_gui()
    gen_pump_distiller_model()
    gen_pump_gui()
    gen_blueprint_icons()
    gen_aircraft_textures()
    gen_palette_textures()
    gen_aircraft_models()
    gen_part_icons()
    gen_data()
    gen_lang()
    print('ok:', len(all_block_names()), 'blocos')
