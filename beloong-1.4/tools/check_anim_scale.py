#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""对比 Blockbench 蓝图与包内动画：找出没有按 0.6305 缩放的 position 通道。

用法:
    python tools/check_anim_scale.py <蓝图.json> <包内动画.json>

蓝图是未缩放的 BB 单位；包内是 ×0.6305418719 后的。
输出每一条不一致的骨骼/帧；没有输出即为干净。
"""
import json
import sys

SCALE = 0.6305418719211823
WATCH_PREFIX = ('Weapon_', 'Prop_')


def as_vec(v):
    if isinstance(v, list) and len(v) == 3 and all(isinstance(x, (int, float)) for x in v):
        return v
    if isinstance(v, dict):
        for key in ('post', 'pre'):
            if key in v:
                return as_vec(v[key])
    return None


def frames(pos):
    if isinstance(pos, list):
        vec = as_vec(pos)
        return {'*': vec} if vec else {}
    out = {}
    if isinstance(pos, dict):
        for t, v in pos.items():
            vec = as_vec(v)
            if vec:
                out[t] = vec
    return out


def check(blueprint_path, packaged_path):
    blueprint = json.load(open(blueprint_path, encoding='utf-8'))['animations']
    packaged = json.load(open(packaged_path, encoding='utf-8'))['animations']
    problems = []
    for anim_name, anim in blueprint.items():
        if anim_name not in packaged:
            continue
        for bone, data in anim.get('bones', {}).items():
            if not bone.startswith(WATCH_PREFIX):
                continue
            src = frames(data.get('position'))
            dst = frames(packaged[anim_name].get('bones', {}).get(bone, {}).get('position'))
            if not src:
                continue
            for t, vec in src.items():
                got = dst.get(t) or (next(iter(dst.values())) if dst else None)
                if got is None:
                    problems.append((anim_name, bone, t, vec, None))
                    continue
                expect = [x * SCALE for x in vec]
                if any(abs(expect[i] - got[i]) > 0.02 for i in range(3)):
                    problems.append((anim_name, bone, t, vec, got))
    return problems


if __name__ == '__main__':
    if len(sys.argv) != 3:
        print(__doc__)
        raise SystemExit(2)
    bad = check(sys.argv[1], sys.argv[2])
    if not bad:
        print('OK: 所有 Weapon_*/Prop_* 的 position 都已按 0.6305 缩放')
    else:
        print('发现 %d 条未缩放/不一致的 position 关键帧:' % len(bad))
        for anim, bone, t, src, got in bad[:80]:
            print('  %-14s %-20s t=%-7s 蓝图=%s 包内=%s' % (anim, bone, t, src, got))
