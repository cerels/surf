# Fluidez de Surf en Android TV

Notas del trabajo de rendimiento del 9 de diciembre de 2026, medido en un Google TV Streamer (Android 14) con la lista "Free public channels" de iptv-org (unos 10 000 canales).

## Resultado

Misma prueba en todos los casos: abrir la lista de canales, bajar por los canales, pasar a la columna de grupos, bajar por los grupos y cerrar.

| Versión | Fotogramas lentos | Mediana | Peor fotograma |
| --- | --- | --- | --- |
| Debug, antes de los cambios | 77 % | 61 ms | 850 ms |
| Release, antes de los cambios | 19 % | 16 ms | 150 ms |
| Release, con los cambios | 3 de 88 | 16 ms | 54 ms |

Un fotograma de 16 ms equivale a 60 fps. Las pulsaciones se enviaron con `adb shell input`, que le quita CPU a la caja, así que con el control remoto real debería ir un poco mejor.

## Qué lo hacía lento y qué se cambió

1. **Era una build de depuración.** En debug, Compose corre sin las optimizaciones del compilador y es unas 4 veces más lento en esta caja. Para juzgar la fluidez hay que usar `assembleRelease`.
2. **La lista y la guía se construían desde cero cada vez que se abrían.** Medir cada texto cuesta casi 1 ms en la CPU del Streamer, y abrir la lista suponía unos 100 ms solo en texto. Ahora los paneles se quedan construidos después del primer uso ([OverlayPanel.kt](../app/src/main/java/app/surf/tv/ui/components/OverlayPanel.kt)). La lista de canales se prepara en segundo plano 1,5 s después de que empieza la imagen, así que el primer OK la abre al instante.
3. **El fundido saturaba la GPU.** Dibujaba el panel entero en un búfer aparte en cada fotograma. Ahora atenúa cada elemento en su sitio (`CompositingStrategy.ModulateAlpha`), y un panel oculto tiene alfa 0, así que no se dibuja.
4. **Los paneles ocultos se recomponían igual.** `heldWhileHidden` les pasa el último estado visible, así que el reloj y los cambios de canal no los tocan mientras nadie los ve.
5. **Recorrer grupos reconstruía la columna de canales en cada paso.** La columna espera a que te detengas en un grupo (180 ms) antes de cambiar. Además, las filas se rellenan en su sitio en lugar de destruirse y crearse de nuevo: sin `key` y con `contentType`.
6. **Cada pulsación recorría los ~10 000 canales.** [ChannelIndex.kt](../app/src/main/java/app/surf/tv/ui/list/ChannelIndex.kt) se construye una vez por lista, fuera del hilo principal. Busca por clave, número y grupo sin recorrer nada.
7. **Las filas de canal se redibujaban con cualquier cambio de estado.** Ahora solo reciben lo que muestran (programa, progreso, favorito, foco), no el estado completo.
8. **Cambiar de canal esperaba 2,5 s de vídeo.** Ahora espera 1 s antes de mostrar imagen ([TvPlayer.kt](../app/src/main/java/app/surf/tv/player/TvPlayer.kt)). No se midió el tiempo de zapping.

## Lo que queda

- Un fotograma de unos 50 ms justo cuando aparecen los canales de un grupo nuevo. En ese momento no hay nada en movimiento, así que se nota como una breve espera, no como un tirón.
- El primer fotograma de la guía tarda unos 85 ms. Aún no se precarga como la lista de canales.

## Cómo medir

La app es `profileable`, así que se pueden grabar trazas de la build release.

```bash
./gradlew :app:assembleRelease
```

```bash
adb -s <device> install -r app/build/outputs/apk/release/app-release.apk
```

Estadísticas de fotogramas: reiniciar, usar la app y leer el resumen.

```bash
adb -s <device> shell dumpsys gfxinfo app.surf.tv reset
```

```bash
adb -s <device> shell dumpsys gfxinfo app.surf.tv | grep -E "Janky|percentile|Slow UI"
```

Traza del sistema, para ver qué fase tarda (composición, medida de texto, dibujo):

```bash
adb -s <device> shell atrace --async_start -b 32000 -a app.surf.tv gfx view input sched
```

```bash
adb -s <device> shell atrace --async_stop -z -a app.surf.tv gfx view input sched > trace.raw
```

El archivo `trace.raw` es texto de atrace comprimido con zlib tras la cabecera `TRACE:`. Se puede abrir en [ui.perfetto.dev](https://ui.perfetto.dev).
