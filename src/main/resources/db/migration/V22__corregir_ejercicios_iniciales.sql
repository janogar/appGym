-- T68 (decisión 115): corrige los ejercicios iniciales que DatosIniciales cargó
-- mal al cortar ejercicios.csv por coma sin entender las comillas. Generado una
-- vez desde el CSV: cada UPDATE pone el nombre, el tipo y el video correctos
-- (video en NULL: ninguna de estas filas lo trae) y solo toca la fila que sigue
-- tal como la dejó la carga rota. No cambia ids, así que planes, resultados y
-- RM siguen apuntando al mismo ejercicio. Un duplicado de nombre que quede lo
-- unifica el entrenador (V18).
UPDATE ejercicio SET nombre = 'ARRANQUE C/PAUSA 2" EN LA RODILLA', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ARRANQUE C/PAUSA 2"" EN LA RODILLA"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'BANCO PLANO CON COLCHON, BODOQUE, ROLO EN EL PECHO', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"BANCO PLANO CON COLCHON' AND tipo = 'BODOQUE';
UPDATE ejercicio SET nombre = 'RECOMENDACION: DOMINADAS Y REMO EN MAQUINA AGARRE CERRADO O "V"', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"RECOMENDACION: DOMINADAS Y REMO EN MAQUINA AGARRE CERRADO O ""V"""' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'REHAB RODI (FLEXIBILIDAD, SILLON CUADRICEPS, PATADAS FRONTALES Y LATERALES)', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"REHAB RODI (FLEXIBILIDAD' AND tipo = 'SILLON CUADRICEPS';
UPDATE ejercicio SET nombre = 'SILLON CUADRICEPS 10"X4XPIERNA', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON CUADRICEPS 10""X4XPIERNA"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON CUADRICEPS 5" ISO + 5 CORTITOS', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON CUADRICEPS 5"" ISO + 5 CORTITOS"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON CUADRICEPS 5" ISO X 5 CORTITOS', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON CUADRICEPS 5"" ISO X 5 CORTITOS"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON DE CUADRICEPS (CON DOLOR ISOMETRICO 10"X4/4, SIN DOLOR 10/10)', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON DE CUADRICEPS (CON DOLOR ISOMETRICO 10""X4/4' AND tipo = 'SIN DOLOR 10/10)"';
UPDATE ejercicio SET nombre = 'SILLON DE CUADRICEPS 10" 5 CORTITOS', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON DE CUADRICEPS 10"" 5 CORTITOS"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON DE CUADRICEPS 10"X10"X10(5/5)', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON DE CUADRICEPS 10""X10""X10(5/5)"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON DE CUADRICEPS 10"X4 POR PIERNA', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON DE CUADRICEPS 10""X4 POR PIERNA"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON DE CUADRICEPS 5" ISO + 5 CORTITOS', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON DE CUADRICEPS 5"" ISO + 5 CORTITOS"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'SILLON DE CUADRICEPS 5"+5CORTITOSX4', tipo = 'P', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"SILLON DE CUADRICEPS 5""+5CORTITOSX4"' AND tipo = 'P';
UPDATE ejercicio SET nombre = 'ACT ESCAPULAR "T" C/BANDA 1 BRAZO', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ACT ESCAPULAR ""T"" C/BANDA 1 BRAZO"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ACT ESCAPULAR "T" POLEA 1 BRAZO', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ACT ESCAPULAR ""T"" POLEA 1 BRAZO"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ACT ESCAPULAR C/T PARED"', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ACT ESCAPULAR C/T PARED"""' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ACT ESCAPULAR CON BANDA 1 BRAZO "T"6/6', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ACT ESCAPULAR CON BANDA 1 BRAZO ""T""6/6"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ACT ESCAPULAR PARED, PARADO', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ACT ESCAPULAR PARED' AND tipo = 'PARADO"';
UPDATE ejercicio SET nombre = 'FLEXIBILIDAD CADENA ANTERIOR CAJONES 15" (ACOSTADO BOCA ABAJO, MANOS ARRIBA DE UN CAJON)', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"FLEXIBILIDAD CADENA ANTERIOR CAJONES 15"" (ACOSTADO BOCA ABAJO' AND tipo = 'MANOS ARRIBA DE UN CAJON)"';
UPDATE ejercicio SET nombre = 'INTERMITENTE 10" TRABAJO X 10 DESCANSO (10 A 15M)', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"INTERMITENTE 10"" TRABAJO X 10 DESCANSO (10 A 15M)"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'INTERMITENTE :) 10" TRABAJO X 10" DESCANSO (10 A 15MINUTOS )', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"INTERMITENTE :) 10"" TRABAJO X 10"" DESCANSO (10 A 15MINUTOS )"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'LANZAMIENTO M.B "RAINBOW"', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"LANZAMIENTO M.B ""RAINBOW"""' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'PLANO DECLINADO 5"+5CORITOSX4', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"PLANO DECLINADO 5""+5CORITOSX4"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ROTACION EXTERNA "T" ACOSTADO', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ROTACION EXTERNA ""T"" ACOSTADO"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ROTACION EXTERNA "W" C/BANDA ISOMETRICO', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ROTACION EXTERNA ""W"" C/BANDA ISOMETRICO"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ROTACION EXTERNA "W" CON SOGA', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ROTACION EXTERNA ""W"" CON SOGA"' AND tipo = 'WU';
UPDATE ejercicio SET nombre = 'ROTACION EXTERNA SOGA "W"', tipo = 'WU', video = NULL
    WHERE creado_por_id IS NULL AND nombre = '"ROTACION EXTERNA SOGA ""W"""' AND tipo = 'WU';
