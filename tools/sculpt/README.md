# Modelo 3D del cuerpo

`anatomy.py` define la anatomía con primitivas SDF (elipsoides y conos redondeados) fusionadas suavemente.
`build.py` la convierte en malla (marching cubes + simplificación), calcula normales, oclusión ambiental y a qué músculo pertenece cada vértice, y exporta `app/src/main/assets/body.bin`.

```
pip install numpy scikit-image fast-simplification
python3 build.py 0.0032 200000 ../../app/src/main/assets/body.bin
```
