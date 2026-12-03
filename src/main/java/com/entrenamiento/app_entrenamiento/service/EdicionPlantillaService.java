package com.entrenamiento.app_entrenamiento.service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.IntFunction;
import java.util.function.Predicate;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.AgregarSeriesRequest;
import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.PlantillaSerie;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlantillaMapper;

// Edición de plantillas (T26). Escribe solo su entrenador: otro entrenador, el
// ADMIN y un jugador reciben 403 (decisiones 13 y 26). Una parte inexistente o
// de otra plantilla, 404. Al quitar o mover, semanas, ejercicios y series se
// renumeran sin huecos; los días conservan su número de 1 a 7 (decisión 22).
// Los UNIQUE de orden se comprueban al confirmar (V10).
@Service
@Transactional
public class EdicionPlantillaService {

    // Unir el primero del día (decisión 121); también lo usa la edición del
    // plan asignado.
    static final String PRIMERO_SIN_ANTERIOR = "El primer ejercicio del día no tiene uno anterior con el que unirse.";

    private final PlantillaRepository plantillas;
    private final PlantillaService plantillaService;
    private final VocabularioEntrenadorService vocabulario;

    public EdicionPlantillaService(
            PlantillaRepository plantillas,
            PlantillaService plantillaService,
            VocabularioEntrenadorService vocabulario) {
        this.plantillas = plantillas;
        this.plantillaService = plantillaService;
        this.vocabulario = vocabulario;
    }

    // Borra la plantilla con todas sus partes (cascada). No afecta planes
    // asignados (decisión 26).
    public void borrar(UsuarioAutenticado autenticado, int id) {
        plantillas.delete(propia(autenticado, id));
    }

    public PlantillaResponse renombrar(UsuarioAutenticado autenticado, int id, String nombre) {
        Plantilla plantilla = propia(autenticado, id);
        String limpio = PlantillaService.limpiar(nombre);
        if (limpio == null) {
            throw new DatosInvalidosException("La plantilla necesita un nombre.");
        }
        plantilla.renombrar(limpio);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Semanas

    public PlantillaResponse agregarSemana(UsuarioAutenticado autenticado, int id, CrearPlantillaRequest.Semana request) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaSemana semana = plantilla.agregarSemana(plantilla.getSemanas().size() + 1);
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        for (CrearPlantillaRequest.Dia dia : request.dias()) {
            agregarDia(semana, dia, cargados);
        }
        return guardar(plantilla);
    }

    public PlantillaResponse quitarSemana(UsuarioAutenticado autenticado, int id, int semanaId) {
        Plantilla plantilla = propia(autenticado, id);
        plantilla.quitarSemana(semana(plantilla, semanaId));
        return PlantillaMapper.aResponse(plantilla);
    }

    public PlantillaResponse moverSemana(UsuarioAutenticado autenticado, int id, int semanaId, int posicion) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaSemana semana = semana(plantilla, semanaId);
        validarPosicion(posicion, plantilla.getSemanas());
        plantilla.moverSemana(semana, posicion);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Días

    public PlantillaResponse agregarDia(
            UsuarioAutenticado autenticado, int id, int semanaId, CrearPlantillaRequest.Dia request) {

        Plantilla plantilla = propia(autenticado, id);
        agregarDia(semana(plantilla, semanaId), request, new HashMap<>());
        return guardar(plantilla);
    }

    public PlantillaResponse quitarDia(UsuarioAutenticado autenticado, int id, int diaId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaDia dia = dia(plantilla, diaId);
        dia.getSemana().quitarDia(dia);
        return PlantillaMapper.aResponse(plantilla);
    }

    public PlantillaResponse moverDia(UsuarioAutenticado autenticado, int id, int diaId, int numero) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaDia dia = dia(plantilla, diaId);
        if (dia.getNumero() != numero) {
            validarDiaLibre(dia.getSemana(), numero);
            dia.getSemana().moverDia(dia, numero);
        }
        return PlantillaMapper.aResponse(plantilla);
    }

    public PlantillaResponse renombrarDia(UsuarioAutenticado autenticado, int id, int diaId, String nombre) {
        Plantilla plantilla = propia(autenticado, id);
        dia(plantilla, diaId).renombrar(PlantillaService.limpiar(nombre));
        return PlantillaMapper.aResponse(plantilla);
    }

    // Todo el contenido del día por los ejercicios nuevos, con sus
    // observaciones, bloques y series ("Importar escritura", decisión 139).
    // Se validan antes de tocar nada: todo o nada.
    public PlantillaResponse reemplazarDia(
            UsuarioAutenticado autenticado, int id, int diaId, List<CrearPlantillaRequest.Ejercicio> request) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaDia dia = dia(plantilla, diaId);
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        validarDia(request, ejercicioId -> plantillaService.ejercicio(ejercicioId, cargados));
        for (PlantillaEjercicio anterior : List.copyOf(dia.getEjercicios())) {
            dia.quitarEjercicio(anterior);
        }
        plantillaService.agregarEjercicios(dia, request, cargados);
        vocabulario.registrarConfirmaciones(autenticado.id(), request, cargados);
        return guardar(plantilla);
    }

    // Al menos un ejercicio; cada uno, sus series y sus bases con las reglas
    // del alta (decisiones 70 y 80). cargar da 404 o 409 como en el alta.
    // También la usa la edición del plan asignado.
    static void validarDia(List<CrearPlantillaRequest.Ejercicio> request, IntFunction<Ejercicio> cargar) {
        if (request == null || request.isEmpty()) {
            throw new DatosInvalidosException("El día necesita al menos un ejercicio.");
        }
        boolean anteriorEnCircuito = false;
        int orden = 1;
        for (CrearPlantillaRequest.Ejercicio delDia : request) {
            anteriorEnCircuito = PlantillaService.validarCircuito(delDia, orden++, anteriorEnCircuito);
            Ejercicio ejercicio = cargar.apply(delDia.ejercicioId());
            for (CrearPlantillaRequest.Serie serie : delDia.series()) {
                PlantillaService.validar(serie);
                if (serie.tipoCarga() == com.entrenamiento.app_entrenamiento.model.TipoCarga.PORCENTAJE_RM) {
                    if (serie.ejercicioBaseId() != null) {
                        cargar.apply(serie.ejercicioBaseId());
                    } else {
                        PlantillaService.basePorDefecto(ejercicio);
                    }
                }
            }
        }
    }

    // Ejercicios del día

    public PlantillaResponse agregarEjercicio(
            UsuarioAutenticado autenticado, int id, int diaId, CrearPlantillaRequest.Ejercicio request) {

        Plantilla plantilla = propia(autenticado, id);
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        plantillaService.agregarEjercicios(dia(plantilla, diaId), List.of(request), cargados);
        vocabulario.registrarConfirmacion(autenticado.id(), request.textoConfirmado(), cargados.get(request.ejercicioId()));
        return guardar(plantilla);
    }

    // Inserta el ejercicio al final del bloque que contiene a ejercicioId con
    // combinadoConAnterior = true (ignora el del body) y renumera 1..N (decisión 135).
    public PlantillaResponse agregarEjercicioAlBloque(
            UsuarioAutenticado autenticado, int id, int ejercicioId, CrearPlantillaRequest.Ejercicio request) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio referencia = ejercicio(plantilla, ejercicioId);
        PlantillaDia dia = referencia.getDia();
        if (Boolean.TRUE.equals(request.circuito()) || request.vueltas() != null) {
            throw new DatosInvalidosException("No se puede iniciar un circuito dentro de un bloque existente.");
        }
        if (esDeCircuito(dia.getEjercicios(), referencia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito) && request.series().size() > 1) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        Ejercicio ejercicio = plantillaService.ejercicio(request.ejercicioId(), cargados);
        for (CrearPlantillaRequest.Serie serie : request.series()) {
            PlantillaService.validar(serie);
            if (serie.tipoCarga() == com.entrenamiento.app_entrenamiento.model.TipoCarga.PORCENTAJE_RM) {
                if (serie.ejercicioBaseId() != null) {
                    plantillaService.ejercicio(serie.ejercicioBaseId(), cargados);
                } else {
                    PlantillaService.basePorDefecto(ejercicio);
                }
            }
        }
        int fin = finDelBloque(dia.getEjercicios(), referencia, PlantillaEjercicio::isCombinadoConAnterior);
        PlantillaEjercicio delDia = dia.insertarEjercicio(
                ejercicio, fin + 2, PlantillaService.limpiar(request.observacion()));
        delDia.combinarConAnterior(true);
        for (CrearPlantillaRequest.Serie serie : request.series()) {
            plantillaService.agregarSerie(delDia, serie, cargados);
        }
        vocabulario.registrarConfirmacion(autenticado.id(), request.textoConfirmado(), ejercicio);
        return guardar(plantilla);
    }

    public PlantillaResponse quitarEjercicio(UsuarioAutenticado autenticado, int id, int ejercicioId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        PlantillaDia dia = delDia.getDia();
        quitarEjercicio(dia.getEjercicios(), delDia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito, PlantillaEjercicio::getVueltas,
                PlantillaEjercicio::combinarConAnterior, PlantillaEjercicio::configurarCircuito,
                dia::quitarEjercicio);
        return PlantillaMapper.aResponse(plantilla);
    }

    public PlantillaResponse moverEjercicio(UsuarioAutenticado autenticado, int id, int ejercicioId, int posicion) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        PlantillaDia dia = delDia.getDia();
        moverEjercicio(dia.getEjercicios(), delDia, posicion, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito, PlantillaEjercicio::getVueltas,
                PlantillaEjercicio::combinarConAnterior, PlantillaEjercicio::configurarCircuito,
                dia::moverEjercicio);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Mueve el bloque entero a otra posición entre los bloques del día (1..N bloques).
    public PlantillaResponse moverBloque(UsuarioAutenticado autenticado, int id, int ejercicioId, int posicion) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        PlantillaDia dia = delDia.getDia();
        moverBloque(dia.getEjercicios(), delDia, posicion, PlantillaEjercicio::isCombinadoConAnterior,
                dia::reordenarEjercicios);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Deja sueltos todos los ejercicios del bloque sin cambiar su orden (idempotente).
    public PlantillaResponse deshacerBloque(UsuarioAutenticado autenticado, int id, int ejercicioId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        deshacerBloque(delDia.getDia().getEjercicios(), delDia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::combinarConAnterior, PlantillaEjercicio::configurarCircuito);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Saca el ejercicio de su bloque dejando unido al resto (idempotente si está suelto).
    public PlantillaResponse sacarDelBloque(UsuarioAutenticado autenticado, int id, int ejercicioId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        PlantillaDia dia = delDia.getDia();
        sacarDelBloque(dia.getEjercicios(), delDia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito, PlantillaEjercicio::getVueltas,
                PlantillaEjercicio::combinarConAnterior, PlantillaEjercicio::configurarCircuito,
                dia::moverEjercicio);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Cambia las vueltas de un circuito desde cualquiera de sus ejercicios (decisión 153).
    public PlantillaResponse cambiarVueltasCircuito(
            UsuarioAutenticado autenticado, int id, int ejercicioId, Integer vueltas) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        cambiarVueltasCircuito(delDia.getDia().getEjercicios(), delDia, vueltas,
                PlantillaEjercicio::isCombinadoConAnterior, PlantillaEjercicio::isCircuito,
                PlantillaEjercicio::configurarCircuito);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Deja sueltos todos los ejercicios del circuito y quita la marca (idempotente).
    public PlantillaResponse deshacerCircuito(UsuarioAutenticado autenticado, int id, int ejercicioId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        deshacerCircuito(delDia.getDia().getEjercicios(), delDia,
                PlantillaEjercicio::isCombinadoConAnterior, PlantillaEjercicio::isCircuito,
                PlantillaEjercicio::combinarConAnterior, PlantillaEjercicio::configurarCircuito);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Une el ejercicio al bloque del anterior del día (decisión 121). El
    // primero del día no tiene anterior: 400.
    public PlantillaResponse unirEjercicio(UsuarioAutenticado autenticado, int id, int ejercicioId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        unirEjercicio(delDia.getDia().getEjercicios(), delDia,
                PlantillaEjercicio::isCombinadoConAnterior, PlantillaEjercicio::isCircuito,
                e -> e.getSeries().size(), PlantillaEjercicio::combinarConAnterior);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Saca el ejercicio del bloque del anterior: empieza un bloque nuevo.
    public PlantillaResponse separarEjercicio(UsuarioAutenticado autenticado, int id, int ejercicioId) {
        Plantilla plantilla = propia(autenticado, id);
        ejercicio(plantilla, ejercicioId).combinarConAnterior(false);
        return PlantillaMapper.aResponse(plantilla);
    }

    @FunctionalInterface
    interface CircuitoSetter<E> {
        void aplicar(E ejercicio, boolean circuito, Integer vueltas);
    }

    private record Rango(int inicio, int fin) {
    }

    private static <E> Rango rangoDelBloque(List<E> ejercicios, E delDia, Predicate<E> esCombinado) {
        int idx = ejercicios.indexOf(delDia);
        int inicio = idx;
        while (inicio > 0 && esCombinado.test(ejercicios.get(inicio))) {
            inicio--;
        }
        int fin = idx;
        while (fin + 1 < ejercicios.size() && esCombinado.test(ejercicios.get(fin + 1))) {
            fin++;
        }
        return new Rango(inicio, fin);
    }

    static <E> int finDelBloque(List<E> ejercicios, E delDia, Predicate<E> esCombinado) {
        return rangoDelBloque(ejercicios, delDia, esCombinado).fin();
    }

    static <E> boolean esDeCircuito(
            List<E> ejercicios, E delDia, Predicate<E> esCombinado, Predicate<E> esCircuito) {
        Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
        return esCircuito.test(ejercicios.get(rango.inicio()));
    }

    static <E> void cambiarVueltasCircuito(
            List<E> ejercicios,
            E delDia,
            Integer vueltas,
            Predicate<E> esCombinado,
            Predicate<E> esCircuito,
            CircuitoSetter<E> fijarCircuito) {

        if (vueltas != null && vueltas < 1) {
            throw new DatosInvalidosException("Las vueltas del circuito deben ser al menos 1.");
        }
        Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
        E cabeza = ejercicios.get(rango.inicio());
        if (!esCircuito.test(cabeza)) {
            throw new DatosInvalidosException("El ejercicio no pertenece a un circuito.");
        }
        fijarCircuito.aplicar(cabeza, true, vueltas);
    }

    static <E> void deshacerCircuito(
            List<E> ejercicios,
            E delDia,
            Predicate<E> esCombinado,
            Predicate<E> esCircuito,
            BiConsumer<E, Boolean> fijarCombinado,
            CircuitoSetter<E> fijarCircuito) {

        Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
        if (!esCircuito.test(ejercicios.get(rango.inicio()))) {
            return;
        }
        deshacerBloque(ejercicios, delDia, esCombinado, fijarCombinado, fijarCircuito);
    }

    static <E> void unirEjercicio(
            List<E> ejercicios,
            E delDia,
            Predicate<E> esCombinado,
            Predicate<E> esCircuito,
            Function<E, Integer> cantidadSeries,
            BiConsumer<E, Boolean> fijarCombinado) {

        int idx = ejercicios.indexOf(delDia);
        if (idx == 0) {
            throw new DatosInvalidosException(PRIMERO_SIN_ANTERIOR);
        }
        if (esCircuito.test(delDia)) {
            throw new DatosInvalidosException("Un circuito no se puede unir al ejercicio anterior.");
        }
        E anterior = ejercicios.get(idx - 1);
        if (esDeCircuito(ejercicios, anterior, esCombinado, esCircuito)) {
            Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
            for (int i = idx; i <= rango.fin(); i++) {
                if (cantidadSeries.apply(ejercicios.get(i)) > 1) {
                    throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
                }
            }
        }
        fijarCombinado.accept(delDia, true);
    }

    static <E> void moverBloque(
            List<E> ejercicios,
            E delDia,
            int posicion,
            Predicate<E> esCombinado,
            Consumer<List<E>> reordenar) {

        List<List<E>> bloques = new ArrayList<>();
        for (int i = 0; i < ejercicios.size(); i++) {
            E actual = ejercicios.get(i);
            if (i == 0 || !esCombinado.test(actual)) {
                bloques.add(new ArrayList<>(List.of(actual)));
            } else {
                bloques.get(bloques.size() - 1).add(actual);
            }
        }
        validarPosicion(posicion, bloques);
        List<E> elegido = bloques.stream()
                .filter(bloque -> bloque.contains(delDia))
                .findFirst()
                .orElseThrow();
        bloques.remove(elegido);
        bloques.add(posicion - 1, elegido);
        List<E> ordenados = new ArrayList<>(ejercicios.size());
        bloques.forEach(ordenados::addAll);
        reordenar.accept(ordenados);
    }

    static <E> void deshacerBloque(
            List<E> ejercicios,
            E delDia,
            Predicate<E> esCombinado,
            BiConsumer<E, Boolean> fijarCombinado,
            CircuitoSetter<E> fijarCircuito) {

        Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
        for (int i = rango.inicio(); i <= rango.fin(); i++) {
            E actual = ejercicios.get(i);
            fijarCombinado.accept(actual, false);
            fijarCircuito.aplicar(actual, false, null);
        }
    }

    static <E> void sacarDelBloque(
            List<E> ejercicios,
            E delDia,
            Predicate<E> esCombinado,
            Predicate<E> esCircuito,
            Function<E, Integer> vueltasDe,
            BiConsumer<E, Boolean> fijarCombinado,
            CircuitoSetter<E> fijarCircuito,
            BiConsumer<E, Integer> moverAPosicion) {

        Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
        if (rango.inicio() == rango.fin()) {
            return;
        }
        int idx = ejercicios.indexOf(delDia);
        if (idx == rango.inicio()) {
            E siguiente = ejercicios.get(rango.inicio() + 1);
            fijarCombinado.accept(siguiente, false);
            if (esCircuito.test(delDia)) {
                Integer vueltas = vueltasDe.apply(delDia);
                fijarCircuito.aplicar(delDia, false, null);
                fijarCircuito.aplicar(siguiente, true, vueltas);
            }
        } else if (idx == rango.fin()) {
            fijarCombinado.accept(delDia, false);
        } else {
            moverAPosicion.accept(delDia, rango.fin() + 1);
            fijarCombinado.accept(delDia, false);
        }
    }

    static <E> void moverEjercicio(
            List<E> ejercicios,
            E delDia,
            int posicion,
            Predicate<E> esCombinado,
            Predicate<E> esCircuito,
            Function<E, Integer> vueltasDe,
            BiConsumer<E, Boolean> fijarCombinado,
            CircuitoSetter<E> fijarCircuito,
            BiConsumer<E, Integer> moverAPosicion) {

        validarPosicion(posicion, ejercicios);
        Rango rango = rangoDelBloque(ejercicios, delDia, esCombinado);
        int idx = ejercicios.indexOf(delDia);
        int destino = posicion - 1;
        E cabeza = ejercicios.get(rango.inicio());
        boolean eraCircuito = esCircuito.test(cabeza);
        Integer vueltas = vueltasDe.apply(cabeza);
        if (destino >= rango.inicio() && destino <= rango.fin()) {
            moverAPosicion.accept(delDia, posicion);
            E nuevaCabeza = ejercicios.get(rango.inicio());
            fijarCombinado.accept(nuevaCabeza, false);
            if (eraCircuito) {
                fijarCircuito.aplicar(nuevaCabeza, true, vueltas);
            }
            for (int i = rango.inicio() + 1; i <= rango.fin(); i++) {
                E miembro = ejercicios.get(i);
                fijarCombinado.accept(miembro, true);
                if (eraCircuito) {
                    fijarCircuito.aplicar(miembro, false, null);
                }
            }
        } else {
            if (idx == rango.inicio() && rango.inicio() < rango.fin()) {
                E siguiente = ejercicios.get(rango.inicio() + 1);
                fijarCombinado.accept(siguiente, false);
                if (eraCircuito) {
                    fijarCircuito.aplicar(siguiente, true, vueltas);
                    fijarCircuito.aplicar(delDia, false, null);
                }
            }
            fijarCombinado.accept(delDia, false);
            moverAPosicion.accept(delDia, posicion);
            if (destino + 1 < ejercicios.size()) {
                fijarCombinado.accept(ejercicios.get(destino + 1), false);
            }
        }
    }

    static <E> void quitarEjercicio(
            List<E> ejercicios,
            E delDia,
            Predicate<E> esCombinado,
            Predicate<E> esCircuito,
            Function<E, Integer> vueltasDe,
            BiConsumer<E, Boolean> fijarCombinado,
            CircuitoSetter<E> fijarCircuito,
            Consumer<E> quitar) {

        int idx = ejercicios.indexOf(delDia);
        if (!esCombinado.test(delDia) && idx + 1 < ejercicios.size()) {
            E siguiente = ejercicios.get(idx + 1);
            if (esCombinado.test(siguiente) && esCircuito.test(delDia)) {
                fijarCircuito.aplicar(siguiente, true, vueltasDe.apply(delDia));
            }
            fijarCombinado.accept(siguiente, false);
        }
        quitar.accept(delDia);
        if (!ejercicios.isEmpty()) {
            fijarCombinado.accept(ejercicios.get(0), false);
        }
    }

    // Pone otro ejercicio del catálogo (activo) en el lugar de uno del día;
    // conserva la observación, el bloque y las series. Las series en % que
    // tomaban el RM del ejercicio reemplazado pasan al nuevo (o a su rmBase si
    // tiene uno activo); las de otro ejercicio base no cambian.
    public PlantillaResponse reemplazarEjercicio(
            UsuarioAutenticado autenticado, int id, int ejercicioId, int nuevoId) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        Ejercicio anterior = delDia.getEjercicio();
        Ejercicio nuevo = plantillaService.ejercicio(nuevoId, new HashMap<>());
        Ejercicio baseNuevo = PlantillaService.baseAlReemplazar(nuevo);
        for (PlantillaSerie serie : delDia.getSeries()) {
            if (mismoEjercicio(serie.getEjercicioBase(), anterior)) {
                serie.cambiarBase(baseNuevo);
            }
        }
        delDia.cambiarEjercicio(nuevo);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Si la base de una serie es el ejercicio dado; también lo usa la edición
    // del plan asignado.
    static boolean mismoEjercicio(Ejercicio base, Ejercicio ejercicio) {
        return base != null && base.getId() == ejercicio.getId();
    }

    public PlantillaResponse cambiarObservacion(
            UsuarioAutenticado autenticado, int id, int ejercicioId, String observacion) {

        Plantilla plantilla = propia(autenticado, id);
        ejercicio(plantilla, ejercicioId).cambiarObservacion(PlantillaService.limpiar(observacion));
        return PlantillaMapper.aResponse(plantilla);
    }

    // Series

    public PlantillaResponse agregarSerie(
            UsuarioAutenticado autenticado, int id, int ejercicioId, CrearPlantillaRequest.Serie request) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        if (esDeCircuito(delDia.getDia().getEjercicios(), delDia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito) && !delDia.getSeries().isEmpty()) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        plantillaService.agregarSerie(delDia, request, new HashMap<>());
        return guardar(plantilla);
    }

    // Varias series al final del ejercicio (decisión 120). La cantidad, cada
    // serie y sus bases se validan antes de agregar: entran todas o ninguna.
    public PlantillaResponse agregarSeries(
            UsuarioAutenticado autenticado, int id, int ejercicioId, List<CrearPlantillaRequest.Serie> series) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        validarCantidad(series);
        if (esDeCircuito(delDia.getDia().getEjercicios(), delDia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito) && delDia.getSeries().size() + series.size() > 1) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        for (CrearPlantillaRequest.Serie serie : series) {
            PlantillaService.validar(serie);
            plantillaService.base(delDia, serie, cargados);
        }
        for (CrearPlantillaRequest.Serie serie : series) {
            plantillaService.agregarSerie(delDia, serie, cargados);
        }
        return guardar(plantilla);
    }

    // Todas las series del ejercicio por las nuevas (decisión 138), con la
    // observación si llega. Se validan antes de tocar nada: todo o nada.
    public PlantillaResponse reemplazarSeries(
            UsuarioAutenticado autenticado,
            int id,
            int ejercicioId,
            List<CrearPlantillaRequest.Serie> series,
            String observacion) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaEjercicio delDia = ejercicio(plantilla, ejercicioId);
        validarCantidad(series);
        if (esDeCircuito(delDia.getDia().getEjercicios(), delDia, PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito) && series.size() > 1) {
            throw new DatosInvalidosException(PlantillaService.UNA_SERIE_CIRCUITO);
        }
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        for (CrearPlantillaRequest.Serie serie : series) {
            PlantillaService.validar(serie);
            plantillaService.base(delDia, serie, cargados);
        }
        for (PlantillaSerie anterior : List.copyOf(delDia.getSeries())) {
            delDia.quitarSerie(anterior);
        }
        for (CrearPlantillaRequest.Serie serie : series) {
            plantillaService.agregarSerie(delDia, serie, cargados);
        }
        if (observacion != null) {
            delDia.cambiarObservacion(PlantillaService.limpiar(observacion));
        }
        return guardar(plantilla);
    }

    // De 1 a 20 series por pedido; también la usa la edición del plan asignado.
    static void validarCantidad(List<CrearPlantillaRequest.Serie> series) {
        if (series == null || series.isEmpty() || series.size() > AgregarSeriesRequest.MAXIMO) {
            throw new DatosInvalidosException("Se agregan de 1 a " + AgregarSeriesRequest.MAXIMO + " series a la vez.");
        }
    }

    public PlantillaResponse quitarSerie(UsuarioAutenticado autenticado, int id, int serieId) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaSerie serie = serie(plantilla, serieId);
        serie.getEjercicioDia().quitarSerie(serie);
        return PlantillaMapper.aResponse(plantilla);
    }

    public PlantillaResponse moverSerie(UsuarioAutenticado autenticado, int id, int serieId, int posicion) {
        Plantilla plantilla = propia(autenticado, id);
        PlantillaSerie serie = serie(plantilla, serieId);
        validarPosicion(posicion, serie.getEjercicioDia().getSeries());
        serie.getEjercicioDia().moverSerie(serie, posicion);
        return PlantillaMapper.aResponse(plantilla);
    }

    // Reemplaza la carga y el volumen de la serie con las reglas del alta
    // (decisión 70); conserva su orden.
    public PlantillaResponse reemplazarSerie(
            UsuarioAutenticado autenticado, int id, int serieId, CrearPlantillaRequest.Serie request) {

        Plantilla plantilla = propia(autenticado, id);
        PlantillaSerie serie = serie(plantilla, serieId);
        PlantillaService.validar(request);
        serie.reemplazar(request.tipoCarga(), request.repeticiones(), request.repeticionesParte2(),
                request.segundos(), Boolean.TRUE.equals(request.alMaximo()), request.porcentaje(), request.kilos(),
                plantillaService.base(serie.getEjercicioDia(), request, new HashMap<>()));
        return PlantillaMapper.aResponse(plantilla);
    }

    // Acceso y búsqueda

    // Solo un ENTRENADOR escribe; después, plantilla inexistente 404 y ajena 403.
    private Plantilla propia(UsuarioAutenticado autenticado, int id) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw sinAcceso();
        }
        Plantilla plantilla = plantillas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plantilla no encontrada"));
        if (plantilla.getEntrenador().getId() != autenticado.id()) {
            throw sinAcceso();
        }
        return plantilla;
    }

    private static PlantillaSemana semana(Plantilla plantilla, int semanaId) {
        return plantilla.getSemanas().stream()
                .filter(semana -> semana.getId() == semanaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Semana no encontrada en la plantilla"));
    }

    private static PlantillaDia dia(Plantilla plantilla, int diaId) {
        return plantilla.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .filter(dia -> dia.getId() == diaId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Día no encontrado en la plantilla"));
    }

    private static PlantillaEjercicio ejercicio(Plantilla plantilla, int ejercicioId) {
        return plantilla.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .filter(delDia -> delDia.getId() == ejercicioId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado en la plantilla"));
    }

    private static PlantillaSerie serie(Plantilla plantilla, int serieId) {
        return plantilla.getSemanas().stream()
                .flatMap(semana -> semana.getDias().stream())
                .flatMap(dia -> dia.getEjercicios().stream())
                .flatMap(delDia -> delDia.getSeries().stream())
                .filter(serie -> serie.getId() == serieId)
                .findFirst()
                .orElseThrow(() -> new RecursoNoEncontradoException("Serie no encontrada en la plantilla"));
    }

    private void agregarDia(PlantillaSemana semana, CrearPlantillaRequest.Dia request, Map<Integer, Ejercicio> cargados) {
        validarDiaLibre(semana, request.numero());
        PlantillaDia dia = semana.insertarDia(request.numero(), PlantillaService.limpiar(request.nombre()));
        plantillaService.agregarEjercicios(dia, request.ejercicios(), cargados);
    }

    private static void validarDiaLibre(PlantillaSemana semana, int numero) {
        if (semana.getDias().stream().anyMatch(dia -> dia.getNumero() == numero)) {
            throw new DatosInvalidosException(
                    "El día " + numero + " ya está en la semana " + semana.getNumero() + ".");
        }
    }

    private static void validarPosicion(int posicion, List<?> partes) {
        if (posicion < 1 || posicion > partes.size()) {
            throw new DatosInvalidosException("La posición va de 1 a " + partes.size() + ".");
        }
    }

    // Las partes nuevas necesitan su id en la respuesta: el flush las inserta
    // en cascada desde la plantilla, que ya está en el contexto.
    private PlantillaResponse guardar(Plantilla plantilla) {
        plantillas.flush();
        return PlantillaMapper.aResponse(plantilla);
    }

    private static AccesoDenegadoException sinAcceso() {
        return new AccesoDenegadoException("No podés editar esta plantilla");
    }
}
