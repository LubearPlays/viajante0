# Viajante 0 — Até Lubear Chegar (Fabric 1.20.1)

Versões: Minecraft 1.20.1 · Yarn 1.20.1+build.10 · Loader 0.15.11 · Fabric API 0.92.2+1.20.1 · Java 17 · Loom 1.5

## Compilar
    gradle wrapper --gradle-version 8.5   # uma vez
    ./gradlew build                        # JAR em build/libs/
    ./gradlew runClient                    # testar

## Comandos de teste (op)
/viajante0 status | spawn | fase <1-5> | reset

## Config: config/viajante0.json
spawnFrequency, terrorIntensity, soundVolume, durationMinutes, reduceVisualEffects, reduceFlashes

## Estado das funcionalidades (NADA foi compilado ou testado ainda)
Implementadas (código escrito, não testado): estrutura Gradle/Fabric, registro da entidade, modelo/renderer/textura
procedural, IA com 5 estados + ESPERANDO no Director, progressão persistente (5 fases), config, comandos, sons
posicionais com sons vanilla como placeholder.
Pendentes: animações dedicadas (aparição/desaparecimento/corrida), eventos de terror variados e distorções
temporais (luz, UI), sons OGG próprios, sistema de sobrevivência/esconderijos, Lubear (modelo, animações,
sequência final — Rescue.java é só placeholder), pacotes de rede para efeitos no cliente, flashes (flag reservada), testes.
