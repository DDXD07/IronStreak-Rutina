package com.ddxd.rutina

/** Biblioteca de movimientos animados y su asignación a cada ejercicio. */
object Moves {

    // ---------- ayudas para escribir poses ----------

    private fun pose(
        hip: P, sh: P, hN: P, hF: P, fN: P, fF: P, head: Number = 0, glow: Number = 0
    ) = Pose(hip, sh, hN, hF, fN, fF, head.toFloat(), glow.toFloat())

    /** De pie, erguido. */
    private fun stand(
        hN: P = p(0.04, 0.88), hF: P = p(0.01, 0.88),
        fN: P = p(0.02, 0), fF: P = p(-0.04, 0),
        hip: P = p(0, 0.88), sh: P = p(0, 1.43), head: Number = 0, glow: Number = 0
    ) = pose(hip, sh, hN, hF, fN, fF, head, glow)

    /** Boca arriba, cabeza a la izquierda, rodillas flexionadas. */
    private fun supine(
        hip: P = p(0, 0.12), sh: P = p(-0.55, 0.12),
        hN: P = p(0.05, 0.06), hF: P = p(0.02, 0.06),
        fN: P = p(0.45, 0), fF: P = p(0.48, 0), head: Number = 0, glow: Number = 0
    ) = pose(hip, sh, hN, hF, fN, fF, head, glow)

    /** Boca abajo en plancha alta (flexión arriba). */
    private fun plankHigh(
        fN: P = p(-0.85, 0.02), fF: P = p(-0.88, 0.02),
        hip: P = p(-0.02, 0.33), sh: P = p(0.55, 0.56),
        hN: P = p(0.55, 0), hF: P = p(0.52, 0), head: Number = 0
    ) = pose(hip, sh, hN, hF, fN, fF, head)

    /** A cuatro patas. */
    private fun quad(
        hN: P = p(0.45, 0), hF: P = p(0.43, 0),
        fN: P = p(-0.55, 0.08), fF: P = p(-0.57, 0.08),
        hip: P = p(-0.1, 0.5), sh: P = p(0.45, 0.55), head: Number = 0
    ) = pose(hip, sh, hN, hF, fN, fF, head)

    /** Sentado en el suelo, piernas estiradas. */
    private fun seatedFloor(
        sh: P = p(-0.04, 0.67), hN: P = p(0.15, 0.15), hF: P = p(0.12, 0.15),
        fN: P = p(0.9, 0.05), fF: P = p(0.88, 0.05), head: Number = 0, glow: Number = 0
    ) = pose(p(0, 0.12), sh, hN, hF, fN, fF, head, glow)

    private fun m(
        frames: List<Pose>, durs: List<Int>, cues: List<String>,
        props: List<Prop> = emptyList(), db: Boolean = false, front: Boolean = false,
        pelvic: Boolean = false, toes: Boolean = false
    ) = Move(frames, durs, cues, props, db, front, pelvic, toes)

    private fun upDown(a: Pose, b: Pose, down: Int = 900, up: Int = 900, holdA: Int = 0, holdB: Int = 0):
        Pair<List<Pose>, List<Int>> {
        val f = mutableListOf<Pose>()
        val d = mutableListOf<Int>()
        f.add(a); d.add(down)
        f.add(b)
        if (holdB > 0) { d.add(holdB); f.add(b) }
        d.add(up)
        if (holdA > 0) { f.add(a); d.add(holdA) }
        return f to d
    }

    private fun mv(
        a: Pose, b: Pose, cues: List<String>, down: Int = 900, up: Int = 900,
        holdA: Int = 0, holdB: Int = 0, props: List<Prop> = emptyList(), db: Boolean = false,
        front: Boolean = false, pelvic: Boolean = false, toes: Boolean = false
    ): Move {
        val (f, d) = upDown(a, b, down, up, holdA, holdB)
        return m(f, d, cues, props, db, front, pelvic, toes)
    }

    // ---------- poses reutilizadas ----------

    private val squatDown = pose(
        p(-0.32, 0.47), p(0.02, 0.92), p(0.55, 0.98), p(0.52, 0.98),
        p(0.02, 0), p(-0.04, 0), head = -20
    )
    private val squatArms = stand(hN = p(0.55, 1.38), hF = p(0.52, 1.38))

    private val bridgeUp = supine(hip = p(0, 0.42), sh = p(-0.5, 0.14))

    // ---------- biblioteca ----------

    val all: Map<String, Move> by lazy { build() }

    private fun build(): Map<String, Move> {
        val mm = LinkedHashMap<String, Move>()

        mm["squat"] = mv(
            squatArms, squatDown,
            listOf("Pies al ancho de hombros", "Baja la cadera atrás como si te sentaras", "Espalda recta y rodillas hacia las puntas"),
            holdB = 200
        )
        mm["wall_sit"] = m(
            listOf(
                pose(p(-0.38, 0.48), p(-0.36, 1.03), p(0.15, 0.55), p(0.12, 0.55), p(0.1, 0), p(0.06, 0)),
                pose(p(-0.38, 0.47), p(-0.36, 1.02), p(0.15, 0.54), p(0.12, 0.54), p(0.1, 0), p(0.06, 0))
            ),
            listOf(1500, 1500),
            listOf("Espalda pegada a la pared", "Rodillas a 90°", "Mantén la posición respirando"),
            props = listOf(Prop.Wall(-0.5f, 1.9f))
        )
        mm["jump_squat"] = m(
            listOf(
                squatArms, squatDown,
                stand(hip = p(0, 1.12), sh = p(0, 1.67), hN = p(0.1, 2.2), hF = p(0.07, 2.2), fN = p(0.02, 0.24), fF = p(-0.04, 0.24))
            ),
            listOf(650, 330, 500),
            listOf("Baja en sentadilla", "Salta con fuerza estirando el cuerpo", "Aterriza suave flexionando las rodillas")
        )
        val lungeUp = stand(hip = p(0, 0.82), sh = p(0, 1.37), fN = p(0.55, 0), fF = p(-0.55, 0.02), hN = p(0.04, 0.82), hF = p(0.01, 0.82))
        val lungeDown = stand(hip = p(0, 0.5), sh = p(0, 1.05), fN = p(0.55, 0), fF = p(-0.55, 0.02), hN = p(0.04, 0.5), hF = p(0.01, 0.5))
        mm["lunge"] = mv(
            lungeUp, lungeDown,
            listOf("Un paso largo adelante", "Baja hasta que ambas rodillas estén a 90°", "Torso erguido, empuja con el talón delantero")
        )
        mm["bulgarian"] = mv(
            stand(hip = p(0, 0.83), sh = p(0.02, 1.38), fN = p(0.45, 0), fF = p(-0.72, 0.45), hN = p(0.06, 0.83), hF = p(0.03, 0.83)),
            stand(hip = p(-0.02, 0.52), sh = p(0.05, 1.06), fN = p(0.45, 0), fF = p(-0.72, 0.45), hN = p(0.08, 0.52), hF = p(0.05, 0.52)),
            listOf("Pie de atrás apoyado en un banco", "Baja con el peso en la pierna delantera", "Rodilla delantera sobre el tobillo"),
            props = listOf(Prop.Box(-0.95f, -0.6f, 0.43f))
        )
        mm["pushup"] = mv(
            plankHigh(),
            plankHigh(hip = p(0.0, 0.16), sh = p(0.5, 0.22)),
            listOf("Manos bajo los hombros", "Cuerpo recto de cabeza a talones", "Baja el pecho casi al suelo y empuja")
        )
        mm["knee_pushup"] = mv(
            plankHigh(fN = p(-0.6, 0.3), fF = p(-0.62, 0.3), hip = p(0, 0.3), sh = p(0.53, 0.55)),
            plankHigh(fN = p(-0.6, 0.3), fF = p(-0.62, 0.3), hip = p(0.02, 0.17), sh = p(0.5, 0.2)),
            listOf("Rodillas apoyadas en el suelo", "Cadera alineada con la espalda", "Baja el pecho y empuja")
        )
        mm["pike"] = mv(
            pose(p(0, 0.98), p(0.35, 0.55), p(0.55, 0), p(0.52, 0), p(-0.45, 0.02), p(-0.48, 0.02)),
            pose(p(0.08, 0.92), p(0.38, 0.45), p(0.55, 0), p(0.52, 0), p(-0.45, 0.02), p(-0.48, 0.02), head = 10),
            listOf("Cadera alta en forma de V invertida", "Baja la cabeza entre las manos", "Empuja hasta estirar los brazos")
        )
        mm["plank"] = m(
            listOf(
                pose(p(-0.1, 0.28), p(0.44, 0.33), p(0.72, 0), p(0.7, 0), p(-0.95, 0.02), p(-0.98, 0.02)),
                pose(p(-0.1, 0.31), p(0.44, 0.34), p(0.72, 0), p(0.7, 0), p(-0.95, 0.02), p(-0.98, 0.02))
            ),
            listOf(1400, 1400),
            listOf("Antebrazos bajo los hombros", "Aprieta abdomen y glúteos", "No hundas ni subas la cadera")
        )
        mm["crunch"] = mv(
            supine(hN = p(-0.68, 0.24), hF = p(-0.66, 0.21)),
            supine(sh = p(-0.48, 0.39), hN = p(-0.62, 0.5), hF = p(-0.6, 0.47), head = 25),
            listOf("Rodillas flexionadas, pies en el suelo", "Sube los hombros contrayendo el abdomen", "Baja despacio sin tirar del cuello"),
            holdB = 250
        )
        mm["situp"] = mv(
            supine(hN = p(-0.2, 0.25), hF = p(-0.22, 0.22)),
            supine(sh = p(-0.05, 0.67), hN = p(0.12, 0.5), hF = p(0.1, 0.48), head = 10),
            listOf("Brazos cruzados en el pecho", "Sube el tronco hasta sentarte", "Baja controlando el movimiento"),
            down = 1000, up = 1100
        )
        mm["leg_raise"] = m(
            listOf(
                supine(fN = p(0.88, 0.08), fF = p(0.89, 0.08)),
                supine(fN = p(0.64, 0.66), fF = p(0.65, 0.65)),
                supine(fN = p(0.15, 0.98), fF = p(0.17, 0.98)),
                supine(fN = p(0.64, 0.66), fF = p(0.65, 0.65))
            ),
            listOf(550, 550, 650, 650),
            listOf("Boca arriba, piernas estiradas", "Sube las piernas hasta la vertical", "Baja despacio sin tocar el suelo")
        )
        mm["hanging_leg_raise"] = mv(
            stand(hip = p(0, 1.18), sh = p(0, 1.73), hN = p(0.03, 2.3), hF = p(0.0, 2.3), fN = p(0.04, 0.29), fF = p(0.0, 0.29)),
            stand(hip = p(-0.05, 1.2), sh = p(0, 1.75), hN = p(0.03, 2.3), hF = p(0.0, 2.3), fN = p(0.84, 1.18), fF = p(0.82, 1.18)),
            listOf("Cuélgate de la barra con brazos estirados", "Sube las piernas sin balancearte", "Baja controlando"),
            props = listOf(Prop.Bar(-0.4f, 0.45f, 2.3f))
        )
        val bikeA = supine(sh = p(-0.48, 0.36), hN = p(-0.62, 0.48), hF = p(-0.6, 0.45), fN = p(0.25, 0.48), fF = p(0.85, 0.2), head = 25)
        val bikeB = supine(sh = p(-0.48, 0.36), hN = p(-0.62, 0.48), hF = p(-0.6, 0.45), fN = p(0.85, 0.2), fF = p(0.25, 0.48), head = 25)
        mm["bicycle"] = m(
            listOf(bikeA, bikeB), listOf(600, 600),
            listOf("Hombros despegados del suelo", "Lleva el codo hacia la rodilla contraria", "Alterna como pedaleando")
        )
        mm["flutter"] = m(
            listOf(
                supine(fN = p(0.86, 0.32), fF = p(0.88, 0.1), sh = p(-0.53, 0.2), head = 20),
                supine(fN = p(0.88, 0.1), fF = p(0.86, 0.32), sh = p(-0.53, 0.2), head = 20)
            ),
            listOf(320, 320),
            listOf("Piernas estiradas y bajas", "Patea arriba y abajo alternando", "Zona lumbar pegada al suelo")
        )
        mm["hollow"] = m(
            listOf(
                supine(sh = p(-0.5, 0.3), hN = p(-1.05, 0.42), hF = p(-1.03, 0.4), fN = p(0.87, 0.25), fF = p(0.88, 0.24), head = 15),
                supine(sh = p(-0.5, 0.28), hN = p(-1.05, 0.39), hF = p(-1.03, 0.37), fN = p(0.87, 0.22), fF = p(0.88, 0.21), head = 15)
            ),
            listOf(1300, 1300),
            listOf("Brazos y piernas estirados y elevados", "Forma una «banana» con el cuerpo", "Lumbar pegada al suelo")
        )
        mm["vup"] = mv(
            supine(hN = p(-1.1, 0.15), hF = p(-1.08, 0.15), fN = p(0.89, 0.1), fF = p(0.9, 0.1)),
            supine(sh = p(-0.3, 0.58), hN = p(0.3, 0.95), hF = p(0.28, 0.93), fN = p(0.55, 0.82), fF = p(0.57, 0.8), head = 15),
            listOf("Tumbado con brazos por encima de la cabeza", "Sube brazos y piernas a la vez", "Toca las puntas y baja despacio")
        )
        mm["russian"] = m(
            listOf(
                pose(p(0, 0.12), p(-0.22, 0.62), p(0.32, 0.55), p(0.24, 0.5), p(0.58, 0.28), p(0.6, 0.27), head = 10),
                pose(p(0, 0.12), p(-0.22, 0.62), p(0.05, 0.42), p(0.0, 0.42), p(0.58, 0.28), p(0.6, 0.27), head = 10)
            ),
            listOf(550, 550),
            listOf("Sentado, tronco inclinado atrás", "Pies elevados", "Gira el tronco llevando las manos a cada lado")
        )
        mm["superman"] = mv(
            pose(p(0, 0.12), p(0.55, 0.12), p(1.12, 0.1), p(1.1, 0.1), p(-0.88, 0.06), p(-0.9, 0.06)),
            pose(p(0, 0.12), p(0.52, 0.28), p(1.05, 0.45), p(1.03, 0.43), p(-0.85, 0.32), p(-0.87, 0.3), head = -15),
            listOf("Boca abajo, brazos estirados al frente", "Eleva brazos y piernas a la vez", "Mantén un segundo y baja"),
            holdB = 400
        )
        mm["bird_dog"] = mv(
            quad(),
            quad(hN = p(1.02, 0.62), fF = p(-0.95, 0.55)),
            listOf("A cuatro patas, espalda neutra", "Estira brazo y pierna contrarios", "Mantén el equilibrio sin girar la cadera"),
            holdB = 500
        )
        mm["cat_cow"] = mv(
            quad(hip = p(-0.1, 0.47), head = -30),
            quad(hip = p(-0.1, 0.55), head = 40),
            listOf("A cuatro patas", "Inhala arqueando la espalda y mirando arriba", "Exhala redondeando la espalda"),
            down = 1400, up = 1400
        )
        mm["child"] = mv(
            quad(),
            pose(p(-0.38, 0.25), p(0.17, 0.2), p(0.82, 0.02), p(0.8, 0.02), p(-0.45, 0.03), p(-0.47, 0.03), head = 20),
            listOf("Desde cuatro patas lleva la cadera a los talones", "Brazos estirados al frente", "Relaja y respira profundo"),
            down = 1600, up = 1600, holdB = 1500
        )
        mm["cobra"] = mv(
            pose(p(0, 0.12), p(0.55, 0.12), p(0.45, 0), p(0.42, 0), p(-0.88, 0.04), p(-0.9, 0.04)),
            pose(p(0, 0.12), p(0.42, 0.5), p(0.45, 0), p(0.42, 0), p(-0.88, 0.04), p(-0.9, 0.04), head = -20),
            listOf("Boca abajo, manos bajo los hombros", "Empuja y eleva el pecho", "Cadera en el suelo, hombros lejos de las orejas"),
            down = 1300, up = 1300, holdB = 1200
        )
        mm["bridge"] = mv(
            supine(), bridgeUp,
            listOf("Boca arriba, rodillas flexionadas", "Eleva la cadera apretando glúteos", "Baja vértebra a vértebra"),
            holdB = 400
        )
        mm["curl"] = mv(
            stand(),
            stand(hN = p(0.2, 1.33), hF = p(0.17, 1.33)),
            listOf("Codos pegados al cuerpo", "Sube el peso doblando los codos", "Baja despacio sin balancearte"),
            db = true
        )
        mm["press"] = mv(
            stand(hN = p(0.12, 1.5), hF = p(0.09, 1.5)),
            stand(hN = p(0.03, 2.0), hF = p(0.0, 2.0)),
            listOf("Pesas a la altura de los hombros", "Empuja hacia arriba sin arquear la espalda", "Baja controlando"),
            db = true
        )
        mm["lateral_raise"] = mv(
            stand(hN = p(0.24, 0.87), hF = p(-0.24, 0.87), fN = p(0.1, 0), fF = p(-0.1, 0)),
            stand(hN = p(0.76, 1.43), hF = p(-0.76, 1.43), fN = p(0.1, 0), fF = p(-0.1, 0)),
            listOf("Brazos a los lados, codos un poco flexionados", "Eleva hasta la altura de los hombros", "Baja despacio"),
            db = true, front = true
        )
        mm["front_raise"] = mv(
            stand(),
            stand(hN = p(0.57, 1.45), hF = p(0.54, 1.45)),
            listOf("Brazos estirados delante", "Sube hasta la altura de los hombros", "Baja sin balancear el tronco"),
            db = true
        )
        val bent = { hN: P, hF: P -> pose(p(-0.2, 0.82), p(0.3, 1.05), hN, hF, p(0.02, 0), p(-0.03, 0), head = -35) }
        mm["row"] = mv(
            bent(p(0.32, 0.48), p(0.29, 0.48)),
            bent(p(0.1, 0.82), p(0.07, 0.82)),
            listOf("Inclina el tronco con la espalda recta", "Tira de los codos hacia atrás", "Junta las escápulas y baja despacio"),
            db = true
        )
        mm["kickback"] = mv(
            bent(p(0.12, 0.78), p(0.09, 0.78)),
            bent(p(-0.25, 0.95), p(-0.28, 0.95)),
            listOf("Tronco inclinado, codo pegado al cuerpo", "Estira el brazo hacia atrás", "Vuelve sin mover el codo"),
            db = true
        )
        mm["deadlift"] = mv(
            stand(),
            pose(p(-0.25, 0.78), p(0.27, 0.97), p(0.3, 0.4), p(0.27, 0.4), p(0.02, 0), p(-0.04, 0), head = -30),
            listOf("Pies al ancho de cadera", "Lleva la cadera atrás con la espalda recta", "Sube apretando glúteos"),
            down = 1100, up = 1000, db = true
        )
        mm["swing"] = mv(
            pose(p(-0.25, 0.76), p(0.25, 0.97), p(0.0, 0.45), p(-0.03, 0.45), p(0.05, 0), p(-0.05, 0), head = -30),
            stand(hN = p(0.58, 1.33), hF = p(0.55, 1.33)),
            listOf("Bisagra de cadera, espalda recta", "Impulsa con la cadera, no con los brazos", "La pesa sube hasta el pecho"),
            down = 500, up = 500, db = true
        )
        val hang = stand(hip = p(0, 1.14), sh = p(0, 1.69), hN = p(0.05, 2.25), hF = p(0.02, 2.25), fN = p(0.06, 0.25), fF = p(0.02, 0.25))
        mm["pullup"] = mv(
            hang,
            stand(hip = p(0.02, 1.47), sh = p(0, 2.02), hN = p(0.05, 2.25), hF = p(0.02, 2.25), fN = p(-0.15, 0.68), fF = p(-0.18, 0.68)),
            listOf("Agarra la barra un poco más ancho que los hombros", "Sube hasta pasar la barbilla", "Baja hasta estirar los brazos"),
            down = 1000, up = 1100, props = listOf(Prop.Bar(-0.4f, 0.5f, 2.25f))
        )
        mm["hang"] = m(
            listOf(hang, stand(hip = p(0, 1.12), sh = p(0.01, 1.67), hN = p(0.05, 2.25), hF = p(0.02, 2.25), fN = p(0.08, 0.23), fF = p(0.04, 0.23))),
            listOf(1500, 1500),
            listOf("Cuélgate con los brazos estirados", "Hombros activos, lejos de las orejas", "Respira y aguanta"),
            props = listOf(Prop.Bar(-0.4f, 0.5f, 2.25f))
        )
        mm["inv_row"] = mv(
            pose(p(-0.05, 0.25), p(0.5, 0.36), p(0.55, 0.95), p(0.52, 0.95), p(-0.92, 0), p(-0.95, 0)),
            pose(p(-0.05, 0.47), p(0.47, 0.7), p(0.55, 0.95), p(0.52, 0.95), p(-0.92, 0), p(-0.95, 0)),
            listOf("Debajo de una barra o mesa firme", "Cuerpo recto, tira del pecho hacia la barra", "Baja despacio"),
            props = listOf(Prop.Bar(0.2f, 0.9f, 0.95f))
        )
        val seatedBench = { hN: P, hF: P -> pose(p(0, 0.52), p(0, 1.07), hN, hF, p(0.45, 0), p(0.42, 0)) }
        mm["pulldown"] = mv(
            seatedBench(p(0.12, 1.68), p(0.09, 1.68)),
            seatedBench(p(0.15, 1.14), p(0.12, 1.14)),
            listOf("Sentado, espalda recta", "Tira de la barra hacia el pecho", "Sube controlando"),
            props = listOf(Prop.Box(-0.35f, 0.2f, 0.45f))
        )
        val bench = listOf(Prop.Box(-0.8f, 0.2f, 0.45f))
        val lyingBench = { hN: P, hF: P -> pose(p(0, 0.53), p(-0.55, 0.53), hN, hF, p(0.55, 0), p(0.52, 0)) }
        mm["bench_press"] = mv(
            lyingBench(p(-0.48, 0.64), p(-0.5, 0.64)),
            lyingBench(p(-0.5, 1.1), p(-0.52, 1.1)),
            listOf("Tumbado en el banco, pies en el suelo", "Empuja el peso hacia arriba", "Baja hasta el pecho controlando"),
            props = bench, db = true
        )
        mm["oh_ext"] = mv(
            stand(hN = p(-0.17, 1.55), hF = p(-0.2, 1.55)),
            stand(hN = p(0.02, 2.0), hF = p(-0.01, 2.0)),
            listOf("Pesa detrás de la cabeza", "Estira los brazos hacia arriba", "Codos cerca de la cabeza"),
            db = true
        )
        mm["dip"] = mv(
            pose(p(-0.12, 0.5), p(-0.15, 1.04), p(-0.25, 0.47), p(-0.28, 0.47), p(0.6, 0), p(0.58, 0)),
            pose(p(-0.12, 0.24), p(-0.14, 0.78), p(-0.25, 0.47), p(-0.28, 0.47), p(0.6, 0), p(0.58, 0)),
            listOf("Manos en el borde de un banco o silla", "Baja doblando los codos hacia atrás", "Empuja hasta estirar los brazos"),
            props = listOf(Prop.Box(-0.65f, -0.18f, 0.45f))
        )
        mm["par_dip"] = mv(
            pose(p(0, 1.27), p(0.03, 1.82), p(0.05, 1.25), p(0.02, 1.25), p(-0.35, 0.5), p(-0.38, 0.5)),
            pose(p(-0.05, 0.98), p(0.02, 1.52), p(0.05, 1.25), p(0.02, 1.25), p(-0.4, 0.2), p(-0.43, 0.2)),
            listOf("Brazos estirados en las paralelas", "Baja hasta que los codos lleguen a 90°", "Empuja hacia arriba"),
            props = listOf(Prop.Bar(-0.2f, 0.4f, 1.25f))
        )
        val walkA = stand(hip = p(0, 0.84), sh = p(0.03, 1.39), fN = p(0.3, 0), fF = p(-0.3, 0), hN = p(-0.2, 0.9), hF = p(0.24, 0.9))
        val walkB = stand(hip = p(0, 0.84), sh = p(0.03, 1.39), fN = p(-0.3, 0), fF = p(0.3, 0), hN = p(0.24, 0.9), hF = p(-0.2, 0.9))
        mm["walk"] = m(listOf(walkA, walkB), listOf(550, 550), listOf("Paso firme", "Brazos acompañan el movimiento", "Mantén un ritmo constante"))
        mm["farmer"] = m(
            listOf(
                stand(hip = p(0, 0.84), sh = p(0, 1.39), fN = p(0.27, 0), fF = p(-0.27, 0)),
                stand(hip = p(0, 0.84), sh = p(0, 1.39), fN = p(-0.27, 0), fF = p(0.27, 0))
            ),
            listOf(600, 600),
            listOf("Una pesa en cada mano", "Camina erguido con hombros atrás", "Abdomen firme"),
            db = true
        )
        val runA = stand(hip = p(0, 0.86), sh = p(0.1, 1.4), fN = p(0.35, 0.08), fF = p(-0.4, 0.38), hN = p(-0.12, 1.02), hF = p(0.33, 1.2), head = -8)
        val runB = stand(hip = p(0, 0.86), sh = p(0.1, 1.4), fN = p(-0.4, 0.38), fF = p(0.35, 0.08), hN = p(0.33, 1.2), hF = p(-0.12, 1.02), head = -8)
        mm["run"] = m(listOf(runA, runB), listOf(380, 380), listOf("Tronco ligeramente inclinado", "Aterriza con la parte media del pie", "Brazos a 90° acompañando"))
        mm["high_knees"] = m(
            listOf(
                stand(fN = p(0.28, 0.55), fF = p(-0.02, 0), hN = p(-0.15, 1.02), hF = p(0.3, 1.15)),
                stand(fN = p(0.02, 0), fF = p(0.26, 0.55), hN = p(0.3, 1.15), hF = p(-0.15, 1.02))
            ),
            listOf(260, 260),
            listOf("Corre en el sitio", "Sube las rodillas a la altura de la cadera", "Mueve los brazos con energía")
        )
        val jjMid = stand(hip = p(0, 0.9), sh = p(0, 1.45), hN = p(0.76, 1.5), hF = p(-0.76, 1.5), fN = p(0.26, 0.06), fF = p(-0.26, 0.06))
        mm["jumping_jack"] = m(
            listOf(
                stand(hN = p(0.25, 0.88), hF = p(-0.25, 0.88), fN = p(0.1, 0), fF = p(-0.1, 0)),
                jjMid,
                stand(hip = p(0, 0.86), sh = p(0, 1.41), hN = p(0.38, 1.98), hF = p(-0.38, 1.98), fN = p(0.42, 0.04), fF = p(-0.42, 0.04)),
                jjMid
            ),
            listOf(170, 170, 170, 170),
            listOf("Salta abriendo piernas", "A la vez sube los brazos por encima de la cabeza", "Vuelve al centro y repite"),
            front = true
        )
        val burpeeLow = pose(p(-0.2, 0.42), p(0.3, 0.45), p(0.5, 0), p(0.47, 0), p(0.02, 0), p(-0.04, 0), head = -20)
        mm["burpee"] = m(
            listOf(
                stand(), burpeeLow, plankHigh(), burpeeLow,
                stand(hip = p(0, 1.1), sh = p(0, 1.65), hN = p(0.1, 2.2), hF = p(0.07, 2.2), fN = p(0.02, 0.22), fF = p(-0.04, 0.22))
            ),
            listOf(420, 320, 320, 380, 450),
            listOf("Baja y apoya las manos", "Salta atrás a plancha", "Vuelve y salta con los brazos arriba")
        )
        mm["mountain"] = m(
            listOf(
                plankHigh(fN = p(-0.22, 0.22), fF = p(-0.87, 0.02), hip = p(-0.02, 0.38)),
                plankHigh(fN = p(-0.87, 0.02), fF = p(-0.22, 0.22), hip = p(-0.02, 0.38))
            ),
            listOf(300, 300),
            listOf("En plancha alta", "Lleva las rodillas al pecho alternando", "Cadera baja y abdomen firme")
        )
        mm["step_up"] = mv(
            stand(hip = p(0.05, 0.86), sh = p(0.08, 1.41), fN = p(0.45, 0.4), fF = p(0.0, 0)),
            stand(hip = p(0.45, 1.28), sh = p(0.47, 1.83), fN = p(0.45, 0.4), fF = p(0.55, 0.62), hN = p(0.5, 1.28), hF = p(0.47, 1.28)),
            listOf("Apoya todo el pie en el banco o escalón", "Sube empujando con esa pierna", "Baja controlando"),
            props = listOf(Prop.Box(0.25f, 0.8f, 0.4f))
        )
        mm["box_jump"] = m(
            listOf(
                stand(), squatDown,
                stand(hip = p(0.72, 1.33), sh = p(0.72, 1.88), fN = p(0.74, 0.45), fF = p(0.68, 0.45), hN = p(0.76, 1.33), hF = p(0.73, 1.33)),
                stand(hip = p(0.72, 1.33), sh = p(0.72, 1.88), fN = p(0.74, 0.45), fF = p(0.68, 0.45), hN = p(0.76, 1.33), hF = p(0.73, 1.33))
            ),
            listOf(500, 380, 600, 500),
            listOf("Baja en media sentadilla", "Salta al cajón con los brazos", "Aterriza suave y baja caminando"),
            props = listOf(Prop.Box(0.45f, 1.0f, 0.45f))
        )
        mm["thruster"] = mv(
            pose(p(-0.32, 0.47), p(0.02, 0.92), p(0.18, 0.95), p(0.15, 0.95), p(0.02, 0), p(-0.04, 0), head = -20),
            stand(hN = p(0.05, 2.0), hF = p(0.02, 2.0)),
            listOf("Pesas en los hombros", "Baja en sentadilla", "Sube y empuja las pesas arriba en un solo gesto"),
            db = true
        )
        val guard = stand(hip = p(0, 0.84), sh = p(0.05, 1.39), fN = p(0.25, 0), fF = p(-0.25, 0), hN = p(0.26, 1.5), hF = p(0.2, 1.45), head = -5)
        mm["boxing"] = m(
            listOf(
                guard, guard.copy(handN = p(0.64, 1.45)), guard, guard.copy(handF = p(0.62, 1.42))
            ),
            listOf(160, 220, 160, 220),
            listOf("Guardia alta, codos cerca", "Golpea estirando y vuelve rápido a la guardia", "Gira la cadera en cada golpe")
        )
        mm["jump_rope"] = mv(
            stand(hip = p(0, 0.86), sh = p(0, 1.41), hN = p(0.18, 0.95), hF = p(0.15, 0.95)),
            stand(hip = p(0, 0.98), sh = p(0, 1.53), hN = p(0.2, 1.05), hF = p(0.17, 1.05), fN = p(0.03, 0.12), fF = p(-0.03, 0.12)),
            listOf("Saltos pequeños sobre las puntas", "Muñecas giran la cuerda", "Codos cerca del cuerpo"),
            down = 220, up = 220, toes = true
        )
        val crank = p(0.3, 0.33)
        val r = 0.17
        fun pedal(a: Double): P = p(crank.x + r * Math.cos(a), crank.y + r * Math.sin(a))
        val cyc = (0 until 4).map { i ->
            val a = Math.PI / 2 * i
            pose(p(0, 0.95), p(0.3, 1.43), p(0.62, 1.15), p(0.59, 1.15), pedal(a), pedal(a + Math.PI), head = -15)
        }
        mm["cycle"] = m(cyc, listOf(220, 220, 220, 220), listOf("Espalda recta, abdomen firme", "Pedalea a ritmo constante", "Rodillas alineadas con los pies"))
        mm["rower"] = mv(
            pose(p(0.25, 0.25), p(0.55, 0.7), p(0.85, 0.5), p(0.82, 0.5), p(0.62, 0.15), p(0.6, 0.15)),
            pose(p(-0.25, 0.25), p(-0.5, 0.75), p(-0.08, 0.68), p(-0.11, 0.68), p(0.62, 0.15), p(0.6, 0.15)),
            listOf("Empuja con las piernas", "Luego inclina el tronco y tira de los brazos", "Vuelve en orden inverso"),
            down = 700, up = 900
        )
        mm["swim"] = m(
            listOf(
                pose(p(0, 0.4), p(0.55, 0.42), p(1.12, 0.45), p(0.2, 0.3), p(-0.88, 0.45), p(-0.88, 0.32)),
                pose(p(0, 0.4), p(0.55, 0.42), p(0.2, 0.3), p(1.12, 0.45), p(-0.88, 0.32), p(-0.88, 0.45))
            ),
            listOf(700, 700),
            listOf("Cuerpo alineado y horizontal", "Brazadas largas alternas", "Patada constante desde la cadera")
        )
        mm["calf"] = mv(
            stand(),
            stand(hip = p(0, 0.98), sh = p(0, 1.53), hN = p(0.04, 0.98), hF = p(0.01, 0.98), fN = p(0.02, 0.1), fF = p(-0.04, 0.1)),
            listOf("De pie, pies paralelos", "Sube sobre las puntas", "Baja despacio los talones"),
            toes = true, holdB = 300
        )
        mm["neck"] = m(
            listOf(stand(), stand(head = 45), stand(), stand(head = -40)),
            listOf(900, 900, 900, 900),
            listOf("Movimientos lentos y suaves", "Lleva la barbilla al pecho y luego atrás", "Sin forzar ni dar tirones")
        )
        val circ = (0 until 8).map { i ->
            val a = Math.PI / 4 * i
            val h = p(0.56 * Math.sin(a), 1.43 - 0.56 * Math.cos(a))
            stand(hN = h, hF = p(h.x - 0.03, h.y))
        }
        mm["arm_circles"] = m(circ, List(8) { 180 }, listOf("Brazos estirados", "Haz círculos amplios y controlados", "Cambia de sentido a mitad"))
        val reachMid = stand(hN = p(0.56, 1.5), hF = p(0.53, 1.5))
        val reachTop = stand(hip = p(0, 0.93), sh = p(0, 1.48), hN = p(0.05, 2.03), hF = p(0.02, 2.03), fN = p(0.02, 0.05), fF = p(-0.04, 0.05))
        mm["reach"] = m(
            listOf(stand(), reachMid, reachTop, reachTop, reachMid),
            listOf(800, 800, 1000, 800, 800),
            listOf("Estira los brazos hacia arriba", "Crece desde la coronilla", "Respira profundo y suelta"),
            toes = true
        )
        mm["ham_stretch"] = mv(
            seatedFloor(),
            seatedFloor(sh = p(0.38, 0.52), hN = p(0.85, 0.12), hF = p(0.83, 0.12), head = 20),
            listOf("Sentado con piernas estiradas", "Inclínate desde la cadera hacia los pies", "Espalda larga, sin rebotes"),
            down = 1600, up = 1600, holdB = 1500
        )
        mm["quad_stretch"] = m(
            listOf(
                stand(fF = p(-0.24, 0.72), hF = p(-0.2, 0.74), hN = p(0.3, 1.2)),
                stand(fF = p(-0.25, 0.74), hF = p(-0.21, 0.76), hN = p(0.3, 1.22))
            ),
            listOf(1600, 1600),
            listOf("Sujeta el pie detrás", "Rodillas juntas", "Empuja la cadera un poco adelante")
        )
        mm["seated_breath"] = m(
            listOf(
                pose(p(0, 0.12), p(0, 0.67), p(0.3, 0.3), p(0.27, 0.3), p(0.55, 0.03), p(0.52, 0.03)),
                pose(p(0, 0.12), p(-0.01, 0.68), p(0.3, 0.32), p(0.27, 0.32), p(0.55, 0.03), p(0.52, 0.03), head = -5)
            ),
            listOf(2000, 2000),
            listOf("Sentado con la espalda recta", "Inhala por la nariz despacio", "Exhala largo y relaja")
        )
        val downdog = pose(p(0, 1.0), p(0.38, 0.58), p(0.6, 0), p(0.57, 0), p(-0.45, 0), p(-0.48, 0), head = 15)
        mm["downdog"] = m(
            listOf(downdog, downdog.copy(hip = p(-0.02, 1.03))),
            listOf(1800, 1800),
            listOf("Manos y pies en el suelo", "Lleva la cadera arriba y atrás", "Talones hacia el suelo")
        )
        mm["sun"] = m(
            listOf(
                stand(),
                stand(hN = p(0.56, 1.5), hF = p(0.53, 1.5)),
                stand(hN = p(0.0, 2.0), hF = p(-0.03, 2.0), head = -15),
                pose(p(-0.12, 0.86), p(0.3, 0.5), p(0.4, 0.02), p(0.37, 0.02), p(0.02, 0), p(-0.04, 0), head = 20),
                plankHigh(),
                pose(p(0, 0.12), p(0.42, 0.5), p(0.45, 0), p(0.42, 0), p(-0.88, 0.04), p(-0.9, 0.04), head = -20),
                downdog
            ),
            listOf(700, 700, 1300, 1300, 1300, 1300, 1600),
            listOf("Encadena las posturas con la respiración", "Arriba, flexión, plancha, cobra y perro", "Movimientos fluidos")
        )
        mm["hip_circle"] = m(
            listOf(
                stand(hip = p(0.08, 0.88), sh = p(0.03, 1.43)), stand(hip = p(0, 0.9), sh = p(0, 1.45)),
                stand(hip = p(-0.08, 0.88), sh = p(-0.03, 1.43)), stand(hip = p(0, 0.86), sh = p(0, 1.41))
            ),
            listOf(500, 500, 500, 500),
            listOf("Manos en la cintura", "Dibuja círculos amplios con la cadera", "Cambia de sentido")
        )
        mm["cossack"] = m(
            listOf(
                stand(hip = p(0.35, 0.5), sh = p(0.3, 1.04), fN = p(0.55, 0), fF = p(-0.55, 0), hN = p(0.4, 1.0), hF = p(0.2, 1.0)),
                stand(hip = p(-0.35, 0.5), sh = p(-0.3, 1.04), fN = p(0.55, 0), fF = p(-0.55, 0), hN = p(-0.2, 1.0), hF = p(-0.4, 1.0))
            ),
            listOf(1100, 1100),
            listOf("Piernas muy abiertas", "Baja hacia un lado estirando la otra pierna", "Pasa al otro lado sin subir del todo"),
            front = true
        )
        mm["side_step"] = m(
            listOf(
                stand(hip = p(0, 0.78), sh = p(0, 1.32), fN = p(0.15, 0), fF = p(-0.15, 0), hN = p(0.25, 0.85), hF = p(-0.25, 0.85)),
                stand(hip = p(0.15, 0.78), sh = p(0.15, 1.32), fN = p(0.45, 0), fF = p(-0.15, 0), hN = p(0.4, 0.85), hF = p(-0.1, 0.85)),
                stand(hip = p(0.3, 0.78), sh = p(0.3, 1.32), fN = p(0.45, 0), fF = p(0.15, 0), hN = p(0.55, 0.85), hF = p(0.05, 0.85))
            ),
            listOf(450, 450, 10),
            listOf("Media sentadilla con banda en las rodillas", "Pasos laterales cortos", "No juntes del todo los pies"),
            front = true
        )
        mm["side_leg"] = mv(
            pose(p(0, 0.15), p(-0.55, 0.17), p(-0.05, 0.03), p(-0.72, 0.35), p(0.88, 0.17), p(0.89, 0.12)),
            pose(p(0, 0.15), p(-0.55, 0.17), p(-0.05, 0.03), p(-0.72, 0.35), p(0.75, 0.62), p(0.89, 0.12)),
            listOf("Tumbado de lado, cuerpo alineado", "Eleva la pierna de arriba", "Baja despacio sin girar la cadera")
        )
        mm["leg_curl"] = mv(
            pose(p(0, 0.12), p(0.55, 0.15), p(0.8, 0.05), p(0.78, 0.05), p(-0.88, 0.06), p(-0.9, 0.06)),
            pose(p(0, 0.12), p(0.55, 0.15), p(0.8, 0.05), p(0.78, 0.05), p(-0.3, 0.55), p(-0.32, 0.55)),
            listOf("Boca abajo, piernas estiradas", "Lleva los talones hacia los glúteos", "Baja controlando")
        )
        mm["leg_ext"] = mv(
            pose(p(0, 0.52), p(-0.05, 1.07), p(0.1, 0.5), p(0.07, 0.5), p(0.4, 0.08), p(0.38, 0.08)),
            pose(p(0, 0.52), p(-0.05, 1.07), p(0.1, 0.5), p(0.07, 0.5), p(0.88, 0.55), p(0.86, 0.55)),
            listOf("Sentado, espalda apoyada", "Estira las rodillas por completo", "Baja despacio"),
            props = listOf(Prop.Box(-0.4f, 0.15f, 0.45f))
        )
        mm["pelvic_tilt"] = mv(
            supine(), supine(hip = p(0, 0.18)),
            listOf("Boca arriba, rodillas flexionadas", "Aplana la zona lumbar contra el suelo", "Suelta y repite despacio"),
            down = 1200, up = 1200
        )
        mm["heel_slide"] = mv(
            supine(),
            supine(fN = p(0.86, 0.04)),
            listOf("Boca arriba, abdomen y suelo pélvico activos", "Desliza un talón hasta estirar la pierna", "Vuelve sin mover la pelvis"),
            down = 1300, up = 1300
        )

        // ----- suelo pélvico (con brillo en la pelvis) -----
        fun kegel(base: Pose, cues: List<String>, props: List<Prop> = emptyList()) = m(
            listOf(base, base.copy(glow = 1f), base.copy(glow = 1f), base),
            listOf(800, 1400, 800, 1600), cues, props = props, pelvic = true
        )
        val kegelCues = listOf("Contrae como si cortaras el flujo de orina", "Mantén sin apretar glúteos ni abdomen", "Relaja por completo y respira")
        mm["kegel_supine"] = kegel(supine(hN = p(0.02, 0.2), hF = p(0.0, 0.2)), kegelCues)
        mm["kegel_seated"] = kegel(
            pose(p(0, 0.52), p(0, 1.07), p(0.42, 0.55), p(0.39, 0.55), p(0.45, 0), p(0.42, 0)),
            kegelCues, props = listOf(Prop.Box(-0.35f, 0.2f, 0.45f))
        )
        mm["kegel_standing"] = kegel(stand(), kegelCues)
        mm["bridge_kegel"] = m(
            listOf(supine(), bridgeUp.copy(glow = 1f), bridgeUp.copy(glow = 1f), supine()),
            listOf(900, 900, 900, 1000),
            listOf("Activa el suelo pélvico antes de subir", "Eleva la cadera manteniendo la contracción", "Baja y relaja"),
            pelvic = true
        )
        mm["squat_kegel"] = m(
            listOf(squatArms, squatDown.copy(glow = 1f), squatArms),
            listOf(900, 900, 600),
            listOf("Activa el suelo pélvico", "Baja en sentadilla manteniéndolo", "Sube y relaja arriba"),
            pelvic = true
        )
        mm["hipopresivo"] = m(
            listOf(
                stand(hN = p(0.25, 0.75), hF = p(0.22, 0.75), sh = p(0.12, 1.42)),
                stand(hN = p(0.25, 0.75), hF = p(0.22, 0.75), sh = p(0.12, 1.42), glow = 1),
                stand(hN = p(0.25, 0.75), hF = p(0.22, 0.75), sh = p(0.12, 1.42), glow = 1),
                stand(hN = p(0.25, 0.75), hF = p(0.22, 0.75), sh = p(0.12, 1.42))
            ),
            listOf(1200, 2500, 1200, 2500),
            listOf("Exhala todo el aire", "Sin inspirar, mete el ombligo hacia dentro y arriba", "Suelta y respira tranquilo"),
            pelvic = true
        )
        mm["breath_pelvic"] = m(
            listOf(supine(hN = p(0.02, 0.2), hF = p(0.0, 0.2)), supine(hN = p(0.02, 0.24), hF = p(0.0, 0.24), glow = 1)),
            listOf(2000, 2500),
            listOf("Inhala dejando que el abdomen suba", "Exhala y contrae suavemente el suelo pélvico", "Ritmo lento"),
            pelvic = true
        )

        return mm
    }

    // ---------- asignación ejercicio → movimiento ----------

    private val rules: List<Pair<List<String>, String>> = listOf(
        // específicos primero
        listOf("remo ergometro") to "rower",
        listOf("flexiones pike", "pino") to "pike",
        listOf("rodillas apoyadas") to "knee_pushup",
        listOf("flexion") to "pushup",
        listOf("fondos en banco") to "dip",
        listOf("fondos") to "par_dip",
        listOf("dominada", "chin-up") to "pullup",
        listOf("piernas colgado") to "hanging_leg_raise",
        listOf("colgad", "colgarse") to "hang",
        listOf("remo invertido", "toalla") to "inv_row",
        listOf("jalon") to "pulldown",
        listOf("face pull", "pajaros", "remo al menton", "y-t-w") to "row",
        listOf("remo") to "row",
        listOf("peso muerto", "buenos dias") to "deadlift",
        listOf("pullover", "press de banca", "press inclinado", "press declinado", "aperturas", "press de pecho", "pec deck", "cruces") to "bench_press",
        listOf("press militar", "press de hombros", "press arnold") to "press",
        listOf("elevaciones laterales") to "lateral_raise",
        listOf("elevaciones frontales") to "front_raise",
        listOf("encogimientos de hombros") to "farmer",
        listOf("circulos de brazos") to "arm_circles",
        listOf("toques de hombro") to "plank",
        listOf("curl femoral") to "leg_curl",
        listOf("press frances", "extension de triceps") to "oh_ext",
        listOf("patada de triceps", "extension en polea") to "kickback",
        listOf("curl", "rodillo", "handgrip", "pinza", "discos") to "curl",
        listOf("paseo del granjero") to "farmer",
        listOf("piernas colgado") to "hanging_leg_raise",
        listOf("elevacion de piernas", "encogimientos inversos", "limpiaparabrisas") to "leg_raise",
        listOf("crunch bicicleta", "bicho muerto") to "bicycle",
        listOf("hollow", "l-sit", "en l") to "hollow",
        listOf("v-ups", "en v", "toques de punta") to "vup",
        listOf("sit-up") to "situp",
        listOf("tijeras", "aleteo", "flutter") to "flutter",
        listOf("giros rusos", "lenador") to "russian",
        listOf("plancha", "rueda abdominal", "giro de cadera", "elevacion lateral de cadera", "copenhague") to "plank",
        listOf("crunch", "abdominales", "toques de talones") to "crunch",
        listOf("superman", "hiperextension", "natacion en el suelo") to "superman",
        listOf("bird dog", "patada de gluteo") to "bird_dog",
        listOf("puente", "hip thrust", "frog") to "bridge",
        listOf("bulgara") to "bulgarian",
        listOf("con salto") to "jump_squat",
        listOf("en pared") to "wall_sit",
        listOf("step-up", "subir al banco", "subir escaleras") to "step_up",
        listOf("zancada") to "lunge",
        listOf("extension de cuadriceps") to "leg_ext",
        listOf("cosaca") to "cossack",
        listOf("caminata lateral") to "side_step",
        listOf("abduccion", "aduccion", "patada lateral", "almeja", "fire hydrant") to "side_leg",
        listOf("sentadilla", "prensa", "sissy") to "squat",
        listOf("kettlebell", "swing") to "swing",
        listOf("pogo", "cuerda", "comba") to "jump_rope",
        listOf("talones", "puntas", "puntillas") to "calf",
        listOf("burpee") to "burpee",
        listOf("jumping jack", "saltos de estrella") to "jumping_jack",
        listOf("escaladores", "paso del oso") to "mountain",
        listOf("rodillas al pecho") to "high_knees",
        listOf("correr", "sprint", "eliptica", "baile") to "run",
        listOf("caminar") to "walk",
        listOf("nadar") to "swim",
        listOf("boxeo") to "boxing",
        listOf("cajon") to "box_jump",
        listOf("thruster") to "thruster",
        listOf("estiramiento de isquiotibiales") to "ham_stretch",
        listOf("estiramiento de cuadriceps") to "quad_stretch",
        listOf("estiramiento de pantorrillas") to "lunge",
        listOf("gato-camello") to "cat_cow",
        listOf("nino") to "child",
        listOf("cobra") to "cobra",
        listOf("paloma", "mariposa") to "seated_breath",
        listOf("rotaciones de cadera") to "hip_circle",
        listOf("circulos de tobillo") to "calf",
        listOf("saludo al sol") to "sun",
        listOf("perro boca abajo") to "downdog"
    )

    private val pelvicRules: List<Pair<List<String>, String>> = listOf(
        listOf("puente") to "bridge_kegel",
        listOf("sentadilla") to "squat_kegel",
        listOf("bird dog") to "bird_dog",
        listOf("almeja") to "side_leg",
        listOf("inclinacion pelvica") to "pelvic_tilt",
        listOf("deslizamiento") to "heel_slide",
        listOf("plancha") to "plank",
        listOf("mariposa") to "seated_breath",
        listOf("nino") to "child",
        listOf("hipopresivo") to "hipopresivo",
        listOf("respiracion") to "breath_pelvic",
        listOf("sentado") to "kegel_seated",
        listOf("de pie") to "kegel_standing"
    )

    private val groupFallback = mapOf(
        "Pecho" to "pushup", "Espalda y trapecio" to "row", "Hombros" to "press",
        "Bíceps" to "curl", "Tríceps" to "oh_ext", "Antebrazos y agarre" to "curl",
        "Abdomen" to "crunch", "Oblicuos" to "russian", "Zona lumbar" to "superman",
        ExerciseCatalog.PELVIC_GROUP to "kegel_supine", "Glúteos" to "bridge",
        "Cuádriceps" to "squat", "Isquiotibiales (femoral)" to "deadlift",
        "Aductores y abductores" to "side_leg", "Pantorrillas y tibiales" to "calf",
        "Cuello" to "neck", "Cardio y cuerpo completo" to "run",
        "Movilidad y estiramientos" to "reach"
    )

    fun keyFor(name: String, group: String): String {
        val n = ExerciseCatalog.normalize(name)
        if (group == "Cuello") return "neck"
        if (group == "Cardio y cuerpo completo" && n.contains("bicicleta")) return "cycle"
        val list = if (group == ExerciseCatalog.PELVIC_GROUP) pelvicRules else rules
        for ((keys, move) in list) {
            if (keys.any { n.contains(it) }) return move
        }
        return groupFallback[group] ?: "reach"
    }

    fun forItem(name: String, group: String): Move = all[keyFor(name, group)] ?: all.getValue("reach")
}
