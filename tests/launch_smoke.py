"""Run a separate NeoForge game directory, using the workspace's CurseForge launcher."""
import argparse
from pathlib import Path
import shutil
import sys

PROJECT = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(PROJECT.parent))
import launch_test


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("profile", choices=("standalone", "winter"))
    args = parser.parse_args()

    test = PROJECT / ".runtime-test" / args.profile
    instance = test / "instance"
    mods = instance / "mods"
    mods.mkdir(parents=True, exist_ok=True)
    jar = PROJECT / "build" / "libs" / "controlsandhints-0.1.1.jar"
    shutil.copy2(jar, mods / jar.name)
    for previous in mods.glob("controlsandhints-[0-9]*.jar"):
        if previous.name != jar.name:
            previous.unlink()
    source = PROJECT.parent / ".runtime-test" / "instance"
    if args.profile == "winter" and not (instance / ".winter-ready").exists():
        for folder in ("mods", "config", "defaultconfigs", "kubejs", "resourcepacks", "easy_npc", "fancymenu_data", "saves"):
            if (source / folder).exists():
                shutil.copytree(source / folder, instance / folder, dirs_exist_ok=True,
                                ignore=shutil.ignore_patterns("session.lock", "controlsandhints*.jar",
                                                              "controlsandhints.json", "wb_rpg_smoke.js"))
        (instance / ".winter-ready").touch()
    if args.profile == "standalone":
        rules = instance / "config" / "controlsandhints" / "rules"
        rules.mkdir(parents=True, exist_ok=True)
        shutil.copy2(PROJECT / "tests" / "fixtures" / "rules.json", rules / "smoke.json")
    options = instance / "options.txt"
    if not options.exists():
        options.write_text("version:3955\nlang:" + ("ru_ru" if args.profile == "winter" else "en_us")
                           + "\nrenderDistance:5\nsimulationDistance:5\nguiScale:2\nenableVsync:true\n"
                           + "maxFps:260\npauseOnLostFocus:false\n"
                           + ('resourcePacks:["vanilla","file/Winterbound_RPG","file/Winterbound_Skills_v0_9_RESOURCEPACK"]\n'
                              if args.profile == "winter" else ""), encoding="utf-8")
    launch_test.TEST = test
    launch_test.PROFILE = instance
    if args.profile == "standalone":
        # On the first run dismiss the missing-world screen, then create this save.
        launch_test.WORLD = "New World"
    return launch_test.run()


if __name__ == "__main__":
    raise SystemExit(main())
