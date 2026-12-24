#!/bin/bash
# Opens IntelliJ IDEA with the published plugin on a small sample project, types /pr, expands it and takes pictures.
set -x
W=$((1280 * SCALE)); H=$((800 * SCALE)); D=$HOME/ide; O=/tmp/out; mkdir -p $D/{config/options,system,plugins,log} $O
unzip -q plugin.zip -d $D/plugins; ls -R $D/plugins | head
cat > $D/idea.properties <<P
idea.config.path=$D/config
idea.system.path=$D/system
idea.plugins.path=$D/plugins
idea.log.path=$D/log
P
cat > $D/config/options/laf.xml <<P
<application><component name="LafManager" autodetect="false"><laf themeId="ExperimentalLight"/></component></application>
P
cat > $D/config/options/ide.general.xml <<P
<application><component name="GeneralSettings"><option name="showTipsOnStartup" value="false"/><option name="confirmExit" value="false"/></component></application>
P
cat > $D/config/options/notifications.xml <<P
<application><component name="NotificationConfiguration" showBalloons="false" systemNotifications="false"/></application>
P
cat > $D/vm.options <<P
-Xmx2g
-Didea.trust.all.projects=true
-Djb.consents.confirmation.enabled=false
-Djb.privacy.policy.text=<!--999.999-->
-Dide.show.tips.on.startup.default.value=false
-Didea.initially.ask.config=never
-Dnosplash=true
-Dide.experimental.ui.onboarding=false
-Dide.newUsersOnboarding=false
-Dide.browser.jcef.enabled=false
-Dide.mac.file.chooser.native=false
-Didea.updates.url=http://127.0.0.1:9
-Dsun.java2d.uiScale=$SCALE
P
P=$HOME/billing-service; mkdir -p $P/src/invoices $P/docs $P/.idea
printf 'spring.application.name=billing-service\nserver.port=8080\n' > $P/src/application.properties
printf '<?xml version="1.0" encoding="UTF-8"?>\n<project version="4"><component name="MarkdownSettings"><option name="splitLayout" value="SHOW_EDITOR"/></component></project>\n' > $P/.idea/markdown.xml
printf '# Billing service\n\nCreates invoices and sends them.\n' > $P/README.md
printf 'invoice.created=Your invoice is ready\ninvoice.paid=Thank you for your payment\n' > $P/src/invoices/messages.properties
printf '# Round invoice totals to cents\n\n' > $P/docs/pull-request.md
export IDEA_PROPERTIES=$D/idea.properties IDEA_VM_OPTIONS=$D/vm.options DISPLAY=:7
Xvfb :7 -screen 0 ${W}x${H}x24 >/dev/null 2>&1 & sleep 1
openbox >/dev/null 2>&1 & sleep 1
/opt/idea/bin/idea $P $P/docs/pull-request.md >$O/idea-out.txt 2>&1 &
for i in $(seq 90); do sleep 2; N=$(xdotool search --onlyvisible --name 'billing-service' 2>/dev/null | tail -1); [ -n "$N" ] && break; done
shot() { import -window root $O/$1.png; }
shot 0-start; wmctrl -l
xdotool windowactivate --sync $N; wmctrl -i -r $N -b add,fullscreen
for i in $(seq 40); do sleep 2; grep -q "Slashtype\|co.slashtype" $D/log/idea.log && grep -q "project.*opened\|Project opening took\|startup.*completed" $D/log/idea.log && break; done
sleep 18; shot 1-open
key() { xdotool key --clearmodifiers "$@"; sleep 1; }
at() { xdotool mousemove $(($1 * SCALE)) $(($2 * SCALE)) click 1; sleep 1; }
run() { key ctrl+shift+a; sleep 2; xdotool type --delay 60 "$1"; sleep 3; key Return; sleep 3; }
at 200 300; key ctrl+End
xdotool key alt+shift+backslash; sleep 3; shot a1-xdotool-shortcut; xdotool search --name . getwindowname %@ 2>/dev/null | sort | uniq -c > $O/a1.txt; key Escape
xdotool keydown Alt_L keydown Shift_L; sleep 0.2; xdotool key --clearmodifiers=0 backslash 2>/dev/null || true; xdotool keyup Shift_L keyup Alt_L; sleep 3; shot a2-held; key Escape
xdotool keydown Alt_L keydown Shift_L; xdotool key 51; xdotool keyup Shift_L keyup Alt_L; sleep 3; shot a3-keycode; key Escape
run 'Insert Snippet'; shot a4-from-action; xdotool search --name . getwindowname %@ 2>/dev/null | sort | uniq -c > $O/a4.txt; key Escape
at 200 300; key ctrl+End; xdotool key alt+shift+semicolon; sleep 1; shot a5-semicolon
xmodmap -pke | sed -n '40,60p' > $O/keys.txt; setxkbmap -query > $O/xkb.txt 2>&1
