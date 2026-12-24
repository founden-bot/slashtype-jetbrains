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
printf '# Billing service\n\nCreates invoices and sends them.\n' > $P/README.md
printf 'invoice.created=Your invoice is ready\ninvoice.paid=Thank you for your payment\n' > $P/src/invoices/messages.properties
printf '# Round invoice totals to cents\n\n' > $P/docs/pull-request.md
export IDEA_PROPERTIES=$D/idea.properties IDEA_VM_OPTIONS=$D/vm.options DISPLAY=:7
Xvfb :7 -screen 0 ${W}x${H}x24 >/dev/null 2>&1 & sleep 1
openbox >/dev/null 2>&1 & sleep 1
/opt/idea/bin/idea.sh $P $P/docs/pull-request.md >$O/idea-out.txt 2>&1 &
for i in $(seq 90); do sleep 2; N=$(xdotool search --onlyvisible --name 'billing-service' 2>/dev/null | tail -1); [ -n "$N" ] && break; done
shot() { import -window root $O/$1.png; }
shot 0-start; wmctrl -l
xdotool windowactivate --sync $N; wmctrl -i -r $N -b add,maximized_vert,maximized_horz
for i in $(seq 40); do sleep 2; grep -q "Slashtype\|co.slashtype" $D/log/idea.log && grep -q "project.*opened\|Project opening took\|startup.*completed" $D/log/idea.log && break; done
sleep 25; shot 1-open
key() { xdotool key --clearmodifiers "$@"; sleep 1; }
key Escape; xdotool mousemove $((700 * SCALE)) $((420 * SCALE)) click 1; sleep 1; key ctrl+End
xdotool type --delay 90 '/pr'; sleep 1; shot 2-typed
key alt+shift+semicolon; sleep 2; shot 3-expanded
key ctrl+shift+a; sleep 2; xdotool type --delay 60 'Slashtype'; sleep 3; shot 4-actions; key Escape; key Escape
xdotool mousemove $((700 * SCALE)) $((420 * SCALE)) click 1; sleep 1; key alt+shift+backslash; sleep 3; shot 5-insert
xdotool type --delay 80 'rev'; sleep 2; shot 6-insert-search; key Escape; sleep 1; shot 7-after; wmctrl -l
