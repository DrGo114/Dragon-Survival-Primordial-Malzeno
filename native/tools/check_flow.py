"""Validate packaged Form and Flow content. Run with the native jar as the argument."""
from pathlib import Path
from zipfile import ZipFile
import json
import sys

with ZipFile(sys.argv[1]) as jar:
    def read(path):
        return json.loads(jar.read(path))

    abilities = 'data/malzeno/dragonsurvival/dragon_ability/'
    card = read(abilities+'form_and_flow.json')
    cost = card['upgrade']['experience_cost']
    linear = cost['value']
    assert [max(cost['min'], min(cost['max'], linear['base'] + i*linear['per_level_above_first']))
            for i in range(card['upgrade']['maximum_level'])] == [1,3,5,7,9,11]
    for icon in card['icon']['texture_entries']:
        name = icon['texture_resource'].split(':')[1]
        jar.getinfo('assets/malzeno/textures/gui/sprites/'+name+'.png')
    for i in range(4):
        jar.getinfo(f'assets/malzeno/textures/gui/zanshin_flash_{i}.png')
    for lang in ['zh_cn','en_us']:
        strings = read(f'assets/malzeno/lang/{lang}.json')
        colors = read(f'assets/malzeno/text/{lang}_colors.json')
        for suffix in ['desc', 'desc_shift']:
            key = 'dragon_ability.malzeno.form_and_flow.'+suffix
            for span in colors[key]:
                assert strings[key].startswith(span['text'],span['start'])
    clips = read('malzeno-clip-ticks.json')
    animations = {}
    for species in ['maiden','primordial']:
        tag = read(f'data/malzeno/tags/dragonsurvival/dragon_ability/{species}.json')
        assert tag['values'].count('malzeno:form_and_flow') == 1
        animations.update(read(f'assets/malzeno/animations/{species}.json')['animations'])
    assert {'Skill0_28K','Skill0_2KK','skill0_28K','skill0_46P','skill0_2KK_HitGround',
            'SpecialSkill_Through','Skill2_MoonlightSonata','Skill3_SunsetSlash'} <= clips.keys()
    spin = animations['Skill3_Wyrmspin']
    assert clips['Skill3_Wyrmspin'] == 7 and spin['loop'] is False
    assert list(spin['bones']['torso']['rotation'].values())[-1] == [0, 0, 360]
    assert animations['WyrmBrake']['animation_length'] == .05
    assert animations['fly_spin']['loop'] is True
    for name in clips:
        base = animations[name]
        fast = animations[name+'_flow']
        assert abs(fast['animation_length'] - base['animation_length']*.8)<1e-5
        for bone, channels in base['bones'].items():
            for channel, track in channels.items():
                if isinstance(track,dict) and all(k.replace('.','',1).isdigit() for k in track):
                    scaled = fast['bones'][bone][channel]
                    assert len(track)==len(scaled)
                    assert all(abs(float(k)*.8-float(u))<1e-5 for k,u in zip(track,scaled))
    print(f'{Path(sys.argv[1]).name}: {len(clips)} fast clips, ranks, tags, sprites and localization passed')
