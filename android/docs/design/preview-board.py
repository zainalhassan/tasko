"""Start a sample offline board in a NEW app.tasko.preview installation."""
import argparse
from datetime import date, timedelta
import json
import os
from pathlib import Path
import subprocess
import sys

PACKAGE = 'app.tasko.preview'


def adb(*args, data=None):
    return subprocess.run(['adb', *args], input=data, text=True, stdout=subprocess.PIPE,
                          check=True).stdout.strip()


def seed(path, content):
    adb('shell', 'run-as', PACKAGE, 'sh', '-c', f"'cat > {path}'", data=content)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('apk')
    parser.add_argument('--schedule', action='store_true', help='Include future dated tasks')
    parser.add_argument('--cards', action='store_true', help='Show project icons, a milestone and priority with time')
    parser.add_argument('--transfers', action='store_true', help='Ungroup tasks, expand both sections and assign left swipe to Won’t do')
    parser.add_argument('--setup', action='store_true', help='Show the first-run wizard')
    parser.add_argument('--dark', action='store_true', help='Start in dark mode')
    args = parser.parse_args()
    if PACKAGE in adb('shell', 'pm', 'list', 'packages', PACKAGE):
        sys.exit('A preview already exists. No files changed.')
    sdk = Path(os.environ.get('ANDROID_HOME', Path.home() / 'Android/Sdk'))
    aapt = sorted(sdk.glob('build-tools/*/aapt'))[-1]
    info = subprocess.check_output([aapt, 'dump', 'badging', args.apk], text=True)
    if not info.startswith(f"package: name='{PACKAGE}'") or 'application-debuggable' not in info:
        sys.exit('Expected the isolated debug preview APK.')
    print(adb('install', args.apk))
    day = adb('shell', 'date', '+%F')
    work = dict(id='work', name='Studio', color='#365FE8')
    home = dict(id='home', name='Home', color='#16815C')
    review = dict(id='review', name='Design review', projectId=work['id'], current=True, total=1, open=1)
    rows = [
        dict(id='bread', title='Pick up fresh bread', project=home),
        dict(id='train', title='Book a train to York', project=home),
        dict(id='plan', title='Review the project timeline', project=work, priority=2, milestone=review),
        dict(id='slides', title='Prepare slides for the design review', project=work,
             subtasks=[dict(id='outline', title='Draft outline', done=True),
                       dict(id='charts', title='Add charts')]),
        dict(id='library', title='Return library books'),
    ]
    if args.cards:
        work.update(icon='work', color='#BA542B')
        home.update(icon='home')
        rows[2].update(remindAt='14:30')
        rows[1].update(priority=3)
        rows[0].update(remindAt='17:00')
    for i, task in enumerate(rows):
        task.update(position=i, dueOn=day)
    done = [dict(id='paid', title='Pay the electricity bill', dueOn=day, done=True, project=home)]
    habits = [dict(id='walk', title='Take a walk', streak=6, best=6, total=18, repeat='daily:2', countToday=1),
              dict(id='read', title='Read for 20 minutes', streak=3, best=8, total=22)]
    board = dict(projects=[work, home], milestones=[review], tasks=rows, rosterOpen=rows, rosterDone=done,
                 rosterDoneToday=done, habits=habits, rosterHabits=habits)
    if args.schedule:
        def later(days):
            return (date.fromisoformat(day) + timedelta(days=days)).isoformat()

        board['rosterDeferred'] = [
            dict(id='brief', title='Write the project brief', startOn=later(1), dueOn=later(4), project=work),
            dict(id='flowers', title='Plant spring flowers', startOn=later(50), dueOn=later(60), project=home),
        ]
    adb('shell', 'run-as', PACKAGE, 'mkdir', '-p', 'shared_prefs', 'files')
    seed('files/tasko-board.json', json.dumps(board))
    transfer_prefs = """<boolean name="group_tasks" value="false"/>
        <boolean name="completed_expanded" value="true"/>
        <boolean name="wont_expanded" value="true"/>
        <string name="swipe_end">wontdo</string>""" if args.transfers else ""
    seed('shared_prefs/tasko.xml', f'''<map>
        <string name="base_url">http://127.0.0.1:1</string>
        <string name="name">{"" if args.setup else "Sample"}</string>
        <string name="theme">{"dark" if args.dark else "light"}</string>
        {transfer_prefs}
        <boolean name="asked_notifications" value="true"/>
    </map>''')
    print(adb('shell', 'am', 'start', '-W', '-n', PACKAGE + '/app.tasko.MainActivity'))
