"""Una ventana con un botón, un campo y una contraseña, o un reproductor de música de mentira: para probar Skycloude en Linux."""
import sys
def di(*a): print(*a, flush=True)
if 'musica' in sys.argv:
    import dbus, dbus.service, dbus.mainloop.glib
    from gi.repository import GLib
    dbus.mainloop.glib.DBusGMainLoop(set_as_default=True); b = dbus.SessionBus(); n = dbus.service.BusName('org.mpris.MediaPlayer2.prueba', b); J = 'org.mpris.MediaPlayer2.Player'
    class R(dbus.service.Object):
        @dbus.service.method('org.freedesktop.DBus.Properties', in_signature='s', out_signature='a{sv}')
        def GetAll(s, i): return {'PlaybackStatus': 'Playing', 'Metadata': dbus.Dictionary({'xesam:title': 'Canción de prueba', 'xesam:artist': dbus.Array(['Uno', 'Dos'], signature='s')}, signature='sv')}
        @dbus.service.method(J)
        def PlayPause(s): di('PlayPause')
        @dbus.service.method(J)
        def Next(s): di('Next')
        @dbus.service.method(J)
        def Previous(s): di('Previous')
    r = R(n, '/org/mpris/MediaPlayer2'); GLib.MainLoop().run()
else:
    import gi
    gi.require_version('Gtk', '3.0')
    from gi.repository import Gtk, Gdk
    w = Gtk.Window(title='Ventana de prueba'); w.set_default_size(520, 420); v = Gtk.Box(orientation=Gtk.Orientation.VERTICAL, spacing=10); w.add(v)
    b = Gtk.Button(label='Tócame'); b.connect('clicked', lambda *_: di('tocado')); b.connect('button-press-event', lambda _, e: di('derecho') if e.button == 3 else None); v.pack_start(b, False, False, 0)
    e = Gtk.Entry(); e.connect('changed', lambda q: di('texto ' + q.get_text())); v.pack_start(e, False, False, 0)
    p = Gtk.Entry(); p.set_visibility(False); p.set_input_purpose(Gtk.InputPurpose.PASSWORD); v.pack_start(p, False, False, 0)
    a = Gtk.EventBox(); a.override_background_color(Gtk.StateFlags.NORMAL, Gdk.RGBA(1, 0, 0, 1)); v.pack_start(a, True, True, 0); w.connect('destroy', Gtk.main_quit); w.show_all(); Gtk.main()
