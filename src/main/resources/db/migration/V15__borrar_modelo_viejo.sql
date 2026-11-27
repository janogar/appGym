-- T33: retiro del modelo viejo de días (decisiones 69 y 78). Borra las tablas
-- de V1 y V2 sin migrar datos (decisión 48). El orden sigue las FK: primero
-- las tablas que apuntan a otras.
DROP TABLE resultado_serie;
DROP TABLE semana_entrenamiento;
DROP TABLE entrenamiento_ejercicios;
DROP TABLE entrenamiento;
DROP TABLE ejercicio_entrenamiento_bloques;
DROP TABLE ejercicio_entrenamiento;
DROP TABLE bloque_repeticiones;
DROP TABLE bloque_repeticiones_parte2;
DROP TABLE bloque_segundos;
DROP TABLE bloque_carga;
