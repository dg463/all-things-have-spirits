"""Final workspace release checks. Not a substitute for the harness verify tool."""
import argparse
import hashlib
import json
from pathlib import Path
from zipfile import ZipFile

parser = argparse.ArgumentParser()
parser.add_argument('--game-tests', type=int, default=7)
expected_tests = parser.parse_args().game_tests
assert expected_tests > 0, 'Expected test count must be positive'
root = Path(__file__).resolve().parent.parent
jar = root / 'build/libs/all_things_have_spirits-1.0-SNAPSHOT.jar'
required = {'MobTickSourceMixin', 'RavagerControlMixin', 'RavagerPassengerMixin',
            'LivingEntityJumpAccessor', 'SealedMountMovementMixin', 'RidingFelsteedTravelMixin',
            'MobConvertToMixin'}
with ZipFile(jar) as z:
    names = set(z.namelist())
    config = json.loads(z.read('all_things_have_spirits.mixins.json'))
    assert required <= set(config['mixins']), 'Missing registered mixins'
    prefix = 'org/example/java/all_things_have_spirits/mixin/'
    for name in required:
        assert prefix + name + '.class' in names, f'Missing bytecode: {name}'
    ownable = z.read(prefix + 'MobOwnableEntityMixin.class')
    assert b'm_21805_' in ownable and b'm_269323_' in ownable, 'Ownable owner bridge missing from release'
    # OwnableEntity 要求 EntityGetter level()（SRG m_9236_）：缺了会让第三方模组在 Ticking entity 时抛 AbstractMethodError 崩服。
    assert b'm_9236_' in ownable and b'net/minecraft/world/level/EntityGetter' in ownable, 'OwnableEntity.level() bridge missing from release'
    assert not any('/regression/' in n or 'CompatGameTests' in n for n in names), 'Test class leaked into release'
    assert 'data/all_things_have_spirits/structures/empty.nbt' not in names, 'Test resource leaked into release'
    assert 'ats.goety-regression.mixins.json' not in names, 'Test parity mixin resource leaked into release'
    assert b'ats.goety-regression' not in z.read('META-INF/MANIFEST.MF'), 'Test parity mixin remains registered'
    compat = z.read('org/example/java/all_things_have_spirits/compat/GoetyServantCompat.class')
    assert b'goetyawaken' in compat and b'apostle_servant' in compat, 'Apostle mapping missing from release'
    core = 'org/example/java/all_things_have_spirits/'
    di_mixin = 'compat.DomesticationInnovationTameableMixin'
    assert di_mixin in config['mixins'], 'DI compatibility mixin missing from config'
    di_mixin_path = prefix + di_mixin.replace('.', '/') + '.class'
    assert di_mixin_path in names, 'Missing DI compatibility mixin bytecode'
    di_bytes = z.read(di_mixin_path)
    for marker in (b'com.github.alexthe668.domesticationinnovation', b'isTamed', b'isPetOf', b'couldBeTamed'):
        assert marker in di_bytes, f'DI compatibility mixin missing {marker!r}'
    assert core + 'compat/DomesticationCompat.class' in names, 'Missing DI compatibility helper'
    di_helper = z.read(core + 'compat/DomesticationCompat.class')
    for marker in (b'domesticationinnovation', b'TameableUtils', b'transferSealOwner'):
        assert marker in di_helper, f'DI compatibility helper missing {marker!r}'
    worm = z.read(core + 'ai/seal/VoidWormSegments.class')
    for marker in (b'alexsmobs', b'void_worm_part', b'getChildId', b'getSplitFromUUID',
                   b'syncSegments', b'onPartJoin'):
        assert marker in worm, f'Void worm segment helper missing {marker!r}'
    seal = z.read(core + 'ai/seal/SealedMobData.class')
    assert b'writeOwnerTag' in seal and b'syncSegments' in seal, 'Non-mob seal write path missing'
    rules = z.read(core + 'ai/seal/TamingRules.class')
    for marker in (b'blacklist', b'whitelist', b'isTameable', b'tamingList', b'ignoresCreative'):
        assert marker in rules, f'Taming list helper missing {marker!r}'
    kill_credit = z.read(core + 'event/PetKillCreditEvents.class')
    # Reobfuscated release jar: PLAYER_KILLED_ENTITY is the SRG field f_10568_, trigger is m_48104_.
    assert b'KilledTrigger' in kill_credit and b'f_10568_' in kill_credit, 'Pet kill credit trigger missing'
    pet_owner = z.read(core + 'ai/seal/PetOwnership.class')
    assert b'playerOwner' in pet_owner and b'getOwnerUUID' in pet_owner, 'Pet ownership resolution missing'
    brain = z.read(core + 'ai/seal/SealedBrainTargeting.class')
    assert b'isBrainDriven' in brain and b'sync' in brain, 'Brain targeting bridge missing'
    hostile = z.read(core + 'ai/seal/SealedAttackHostileGoal.class')
    assert b'SealedBrainTargeting' in hostile, 'Brain target sync not wired into hostile goal'
    conversion = z.read(core + 'ai/seal/ConversionInheritance.class')
    for marker in (b'inherit', b'resolveOwner', b'copyOwner', b'SealedMobGoals'):
        assert marker in conversion, f'Conversion inheritance helper missing {marker!r}'
    guide_item = z.read(core + 'item/GuideItem.class')
    assert b'ANIMAL_PEACE' in guide_item and b'guide.animal_peace' in guide_item, 'Guide item tooltip missing'
    guide_kind = z.read(core + 'ai/guide/GuideKind.class')
    for marker in (b'ANIMAL_FRIENDSHIP', b'ENVIRONMENTAL', b'PEACE'):
        assert marker in guide_kind, f'Guide kind missing {marker!r}'
    guide_effects = z.read(core + 'ai/guide/GuideEffects.class')
    for marker in (b'carried', b'isAnimal', b'protectsOwnerPets', b'AtsGuideHintTick', b'PetOwnership'):
        assert marker in guide_effects, f'Guide effects helper missing {marker!r}'
    animal_events = z.read(core + 'event/AnimalFriendshipEvents.class')
    for marker in (b'GuideEffects', b'LivingChangeTargetEvent', b'LevelTickEvent'):
        assert marker in animal_events, f'Animal friendship events missing {marker!r}'
    env_events = z.read(core + 'event/EnvironmentalGuideEvents.class')
    for marker in (b'onMobGriefing', b'protectsOwnerPets', b'EntityMobGriefingEvent', b'ExplosionEvent'):
        assert marker in env_events, f'Environmental guide events missing {marker!r}'
    for guide in ('animal_friendship_guide', 'environmental_guide', 'peace_guide', 'wild_hunt_guide'):
        assert f'assets/all_things_have_spirits/models/item/{guide}.json' in names, f'Missing model: {guide}'
        assert f'assets/all_things_have_spirits/textures/item/{guide}.png' in names, f'Missing texture: {guide}'
        assert f'data/all_things_have_spirits/recipes/{guide}.json' in names, f'Missing recipe: {guide}'
    config = z.read(core + 'Config.class')
    wild_item = z.read(core + 'item/WildHuntGuideItem.class')
    for marker in (b'AtsHuntedTypes', b'recordHunt', b'scrollStart', b'wild_hunt'):
        assert marker in wild_item, f'Wild hunt guide item missing {marker!r}'
    wild_effects = z.read(core + 'ai/guide/WildHuntGuideEffects.class')
    for marker in (b'findItemInBag', b'damageMultiplier', b'applyToPet', b'isHuntTarget'):
        assert marker in wild_effects, f'Wild hunt effects helper missing {marker!r}'
    wild_events = z.read(core + 'event/WildHuntGuideEvents.class')
    for marker in (b'LivingDamageEvent', b'LivingTickEvent'):
        assert marker in wild_events, f'Wild hunt events missing {marker!r}'
    assert b'wildHuntDamagePerType' in config and b'wildHuntHealthPerType' in config, 'Wild hunt config keys missing'
    for marker in (b'listMode', b'contract', b'royal', b'requireHealthBelowPlayer',
                   b'maxHealthFraction', b'bossMaxHealthFraction', b'maxHealthAbsolute',
                   b'consumeOnFailure', b'consumeOnSuccess', b'protectRange',
                   b'allSoulsRingCapacity', b'frisbeeMaxBounces',
                   b'blockTamedMobGriefing', b'preventAnimalHostility', b'scanIntervalTicks',
                   b'inheritOwnerOnConversion', b'conversionConflict'):
        assert marker in config, f'Config key missing from release: {marker!r}'
    assert b'magicNumber' not in config and b'logDirtBlock' not in config, 'Template config keys remain'
    policy = z.read(core + 'ai/seal/SealPolicy.class')
    assert b'isBossWeakEnough' in policy and b'chanceFor' in policy, 'Configurable seal policy missing'
    ownership = z.read(core + 'compat/GoetyOwnershipCompat.class')
    assert b'getOwnerId' in ownership and b'playerOwner' in ownership, 'Native ownership compatibility missing'
    assert b'ownsForSynchronization' in ownership and b'synchronizeForTaming' in ownership, 'Native owner sync bridge missing'
    authority = z.read(core + 'ai/seal/TamingOwnership.class')
    assert b'getOwnerUUID' in authority and b'ownsForSynchronization' in authority, 'Canonical sync ownership missing'
    taming = z.read(core + 'item/TamingContractSealItem.class')
    assert b'TamingOwnership' in taming and b'taming_contract_seal.synced' in taming, 'Owner-only sync path missing'
    for language in ('zh_cn', 'en_us'):
        strings = json.loads(z.read(f'assets/all_things_have_spirits/lang/{language}.json'))
        assert 'message.all_things_have_spirits.taming_contract_seal.synced' in strings, f'Sync translation missing: {language}'
        assert 'message.all_things_have_spirits.taming_contract_seal.sync_failed' in strings, f'Sync failure translation missing: {language}'
        assert 'message.all_things_have_spirits.taming_contract_seal.not_tameable' in strings, f'List refusal translation missing: {language}'
        for tooltip in ('chance', 'boss_allowed', 'boss_denied', 'health.below_player',
                        'health.fraction', 'health.absolute', 'health.none', 'health.any',
                        'list_whitelist', 'list_blacklist', 'sync'):
            assert f'tooltip.all_things_have_spirits.taming.{tooltip}' in strings, f'Missing tooltip {tooltip}: {language}'
    for language in ('zh_cn', 'en_us'):
        strings = json.loads(z.read(f'assets/all_things_have_spirits/lang/{language}.json'))
        for key in ('item.all_things_have_spirits.animal_friendship_guide',
                    'item.all_things_have_spirits.environmental_guide',
                    'item.all_things_have_spirits.peace_guide',
                    'tooltip.all_things_have_spirits.guide.animal_peace',
                    'tooltip.all_things_have_spirits.guide.environment',
                    'item.all_things_have_spirits.wild_hunt_guide',
                    'tooltip.all_things_have_spirits.wild_hunt.rule',
                    'tooltip.all_things_have_spirits.wild_hunt.progress',
                    'tooltip.all_things_have_spirits.wild_hunt.shift',
                    'tooltip.all_things_have_spirits.wild_hunt.empty',
                    'tooltip.all_things_have_spirits.wild_hunt.scroll'):
            assert key in strings, f'Missing guide translation {key}: {language}'
    ring = z.read(core + 'item/AllSoulsRingItem.class')
    assert b'GoetyOwnershipCompat' in ring and b'Passengers' in ring and b'Leash' in ring, 'Native ring safety missing'
    assert b'isNativeOwnedMob' in ring and b'saveRingState' in ring, 'Native owned-creature snapshot missing'
    assert b'UNLOADED_TO_CHUNK' in ring, 'Native storage incorrectly uses destructive removal'
    assert b'saveRingState' in ownership and b'isHostile' in ownership, 'Explicit native hostility snapshot missing'
    assert b'isRingOwner' in ownership and b'hasConfirmableOwner' in ownership, 'Ring capture authority missing'
    assert b'onLeftClickEntity' in ring and b'isRingOwner' in ring, 'Item left-click capture entry missing'
    events = z.read(core + 'event/AllSoulsRingEvents.class')
    assert b'AttackEntityEvent' not in events, 'Duplicate capture entry remains in release'
    combat = z.read(core + 'event/TamingContractSealEvents.class')
    assert b'isTamedOwner' in combat and b'onFriendlyHurt' in combat, 'Two-way friendly protection missing'
    assert not any(n.startswith(('net/mcreator/', 'software/bernie/')) or n.endswith('.jar') for n in names), 'Optional dependency bundled into release'
    refmap = z.read('all_things_have_spirits.refmap.json').decode('utf-8')
    for method in ('getRiddenInput', 'getRiddenSpeed', 'tickRidden', 'getControllingPassenger', 'serverAiStep'):
        assert method in refmap, f'Missing runtime remap: {method}'
    optional = z.read(prefix + 'RidingFelsteedTravelMixin.class')
    assert b'm_7023_' in optional and b'travel(' in optional, 'Optional travel targets missing dev/SRG selectors'
    assert b'Lnet/minecraft/world/phys/Vec3;' in optional, 'Missing travel descriptor'

raw = (root / 'build/compat-run/logs/latest.log').read_bytes()
try:
    log = raw.decode('utf-8')
except UnicodeDecodeError:
    log = raw.decode('gb18030')
assert f'{expected_tests} GAME TESTS COMPLETE' in log and f'All {expected_tests} required tests passed' in log, 'Latest runtime acceptance did not pass all required tests'
(root / 'build/compat-tests-log.txt').write_text(log, encoding='utf-8')
result = {'status': 'PASS', 'runtimeGameTests': expected_tests,
          'jarSha256': hashlib.sha256(jar.read_bytes()).hexdigest(),
          'limitations': ['No real client GUI/keyboard test', 'No actual multiplayer network sync test',
                          'Rider physics uses a test-only locally controlled Player; server interaction uses a detached mock ServerPlayer',
                          'Native servant tests use mock players and a test-local profile cache, not online authentication']}
(root / 'build/compat-acceptance.json').write_text(json.dumps(result, ensure_ascii=False, indent=2), encoding='utf-8')
print(json.dumps(result, ensure_ascii=False, indent=2))
