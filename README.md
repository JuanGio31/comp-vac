# comp-vac

Compilador educativo con una IDE de escritorio Swing para los lenguajes PigLatin, Y y Zetariano. La aplicación puede generar cuádruplas TAC, C3D, C y ensamblador RISC-V.

## Requisitos

- **JDK 21** (incluye `javac` y `java`).
- **Apache Maven** para resolver dependencias, compilar y empaquetar el proyecto.
- **Conexión a Internet** para descargar las dependencias Maven.
- **Entorno gráfico** compatible con Swing para abrir la IDE.
- **GCC** (opcional): solo se necesita para compilar y ejecutar desde la IDE el código C generado.
- Un shell disponible para la terminal integrada (`cmd.exe` en Windows; `bash`/`sh` en Linux y macOS).

## Preparar dependencias necesarias

Antes de compilar, hay que asegurarse de que Maven pueda resolver `ide-ui` y RARS. El repositorio de `comp-vac` no publica `ide-ui` como dependencia Maven, y el repositorio local incluido contiene el descriptor de RARS pero no su archivo JAR.

### Instalar `ide-ui`

`comp-vac` necesita `org.giov:ide-ui:1.0.0`. Descargar el [código fuente de ide-ui en ZIP](https://github.com/JuanGio31/ide-ui/archive/refs/heads/main.zip) o visitar su [repositorio en GitHub](https://github.com/JuanGio31/ide-ui), se debe extraer el ZIP y, desde la carpeta extraída que contiene `pom.xml`, ejecutar:

```bash
mvn install
```

Esto compila e instala el artefacto en el repositorio local de Maven para que `comp-vac` pueda utilizarlo.

### Instalar RARS 1.6

Descargar el [JAR oficial de RARS 1.6](https://github.com/TheThirdOne/rars/releases/download/v1.6/rars1_6.jar). Instálalo en el repositorio local de Maven con las coordenadas que declara el proyecto (reemplaza la ruta por la ubicación del archivo descargado):

```bash
mvn install:install-file -Dfile=/ruta/a/rars1_6.jar -DgroupId=org.giov.vendor -DartifactId=rars -Dversion=1.6 -Dpackaging=jar
```

## Compilar y ejecutar

Desde la raíz de este repositorio, entra en la carpeta que contiene el `pom.xml` de la aplicación y empaqueta el proyecto:

```bash
cd comp-vac
mvn clean package
```

El JAR ejecutable se genera en `target/comp-vac-1.0-SNAPSHOT.jar`. Inicia la IDE con:

```bash
java -jar target/comp-vac-1.0-SNAPSHOT.jar
```

También puedes abrir un proyecto directamente pasando su carpeta como argumento:

```bash
java -jar target/comp-vac-1.0-SNAPSHOT.jar /ruta/al/proyecto
```

Para ejecutar las pruebas automatizadas, desde la carpeta que contiene el `pom.xml`:

```bash
mvn test
```
