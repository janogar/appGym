package com.entrenamiento.app_entrenamiento.service;

import java.time.Instant;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.entrenamiento.app_entrenamiento.dto.CrearPlantillaRequest;
import com.entrenamiento.app_entrenamiento.dto.EntrenadorDestinoRequest;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResponse;
import com.entrenamiento.app_entrenamiento.dto.PlantillaResumenResponse;
import com.entrenamiento.app_entrenamiento.model.Ejercicio;
import com.entrenamiento.app_entrenamiento.model.Plantilla;
import com.entrenamiento.app_entrenamiento.model.PlantillaDia;
import com.entrenamiento.app_entrenamiento.model.PlantillaEjercicio;
import com.entrenamiento.app_entrenamiento.model.PlantillaSemana;
import com.entrenamiento.app_entrenamiento.model.Rol;
import com.entrenamiento.app_entrenamiento.model.TipoCarga;
import com.entrenamiento.app_entrenamiento.repository.EjercicioRepository;
import com.entrenamiento.app_entrenamiento.repository.PlantillaRepository;
import com.entrenamiento.app_entrenamiento.repository.UsuarioRepository;
import com.entrenamiento.app_entrenamiento.security.UsuarioAutenticado;
import com.entrenamiento.app_entrenamiento.service.excepcion.AccesoDenegadoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.ConflictoException;
import com.entrenamiento.app_entrenamiento.service.excepcion.DatosInvalidosException;
import com.entrenamiento.app_entrenamiento.service.excepcion.RecursoNoEncontradoException;
import com.entrenamiento.app_entrenamiento.service.mapper.PlantillaMapper;

// Plantillas del entrenador (sección 5). Son privadas de su entrenador; el
// ADMIN las lee pero no las escribe (decisiones 13 y 26), salvo pasar a otro
// entrenador las de uno dado de baja (decisión 83); un jugador no las ve.
@Service
@Transactional
public class PlantillaService {

    static final String UNA_SERIE_CIRCUITO = "Cada ejercicio de un circuito lleva una sola serie.";

    private final PlantillaRepository plantillas;
    private final EjercicioRepository ejercicios;
    private final UsuarioRepository usuarios;

    public PlantillaService(
            PlantillaRepository plantillas,
            EjercicioRepository ejercicios,
            UsuarioRepository usuarios) {

        this.plantillas = plantillas;
        this.ejercicios = ejercicios;
        this.usuarios = usuarios;
    }

    // Crea la plantilla completa del entrenador autenticado. Un ejercicio
    // inexistente (del día o base) da 404 y uno desactivado, 409; una serie
    // con campos que no corresponden a su tipo de carga, 400.
    public PlantillaResponse crear(UsuarioAutenticado autenticado, CrearPlantillaRequest request) {
        if (autenticado.rol() != Rol.ENTRENADOR) {
            throw new AccesoDenegadoException("Solo un entrenador puede crear plantillas");
        }
        String nombre = limpiar(request.nombre());
        if (nombre == null) {
            throw new DatosInvalidosException("La plantilla necesita un nombre.");
        }

        Plantilla plantilla = new Plantilla(usuarios.getReferenceById(autenticado.id()), nombre, Instant.now());
        Map<Integer, Ejercicio> cargados = new HashMap<>();
        int numeroSemana = 1;
        for (CrearPlantillaRequest.Semana semanaRequest : request.semanas()) {
            PlantillaSemana semana = plantilla.agregarSemana(numeroSemana);
            Set<Integer> numerosDeDia = new HashSet<>();
            for (CrearPlantillaRequest.Dia diaRequest : semanaRequest.dias()) {
                if (!numerosDeDia.add(diaRequest.numero())) {
                    throw new DatosInvalidosException(
                            "El día " + diaRequest.numero() + " está repetido en la semana " + numeroSemana + ".");
                }
                PlantillaDia dia = semana.agregarDia(diaRequest.numero(), limpiar(diaRequest.nombre()));
                agregarEjercicios(dia, diaRequest.ejercicios(), cargados);
            }
            numeroSemana++;
        }
        return PlantillaMapper.aResponse(plantillas.save(plantilla));
    }

    // El entrenador ve las suyas; el ADMIN, todas. La más nueva primero.
    @Transactional(readOnly = true)
    public List<PlantillaResumenResponse> listar(UsuarioAutenticado autenticado) {
        List<Plantilla> lista = switch (autenticado.rol()) {
            case ENTRENADOR -> plantillas.findByEntrenadorIdOrderByCreadaEnDescIdDesc(autenticado.id());
            case ADMIN -> plantillas.findAllByOrderByCreadaEnDescIdDesc();
            case JUGADOR -> throw sinAcceso();
        };
        return lista.stream().map(PlantillaMapper::aResumen).toList();
    }

    // Su entrenador o el ADMIN; otro entrenador o un jugador, 403.
    @Transactional(readOnly = true)
    public PlantillaResponse obtener(UsuarioAutenticado autenticado, int id) {
        if (autenticado.rol() == Rol.JUGADOR) {
            throw sinAcceso();
        }
        Plantilla plantilla = plantillas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plantilla no encontrada"));
        if (autenticado.rol() == Rol.ENTRENADOR && plantilla.getEntrenador().getId() != autenticado.id()) {
            throw sinAcceso();
        }
        return PlantillaMapper.aResponse(plantilla);
    }

    // El ADMIN pasa la plantilla de un entrenador dado de baja a otro activo
    // (decisiones 11 y 83), que la usa como propia. Los planes ya asignados desde
    // ella no cambian. Su entrenador sigue activo o el destino está dado de baja,
    // 409; sin entrenadorId o con el mismo, 400. No se audita.
    public PlantillaResponse transferir(UsuarioAutenticado autenticado, int id, EntrenadorDestinoRequest request) {
        BajaEntrenadorService.verificarAdmin(autenticado);
        Plantilla plantilla = plantillas.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("Plantilla no encontrada"));
        if (request == null || request.entrenadorId() == null) {
            throw new DatosInvalidosException("Falta entrenadorId.");
        }
        if (plantilla.isActiva()) {
            throw new ConflictoException("Su entrenador sigue activo: solo se pasan plantillas inactivas.");
        }
        if (plantilla.getEntrenador().getId() == request.entrenadorId()) {
            throw new DatosInvalidosException("La plantilla ya es de ese entrenador.");
        }
        plantilla.transferir(BajaEntrenadorService.destino(usuarios, request.entrenadorId()));
        return PlantillaMapper.aResponse(plantillas.save(plantilla));
    }

    // También lo usa EdicionPlantillaService: los ejercicios van después de los
    // que ya tiene el día. combinadoConAnterior se guarda salvo en el primero
    // del día, que nunca va combinado (decisión 121).
    void agregarEjercicios(
            PlantillaDia dia,
            List<CrearPlantillaRequest.Ejercicio> ejerciciosRequest,
            Map<Integer, Ejercicio> cargados) {

        List<PlantillaEjercicio> existentes = dia.getEjercicios();
        boolean anteriorEnCircuito = !existentes.isEmpty() && EdicionPlantillaService.esDeCircuito(
                existentes,
                existentes.get(existentes.size() - 1),
                PlantillaEjercicio::isCombinadoConAnterior,
                PlantillaEjercicio::isCircuito);
        int ordenValidacion = existentes.size() + 1;
        for (CrearPlantillaRequest.Ejercicio ejercicioRequest : ejerciciosRequest) {
            anteriorEnCircuito = validarCircuito(ejercicioRequest, ordenValidacion++, anteriorEnCircuito);
        }

        int orden = existentes.size() + 1;
        for (CrearPlantillaRequest.Ejercicio ejercicioRequest : ejerciciosRequest) {
            Ejercicio ejercicio = ejercicio(ejercicioRequest.ejercicioId(), cargados);
            PlantillaEjercicio delDia = dia.agregarEjercicio(ejercicio, orden, limpiar(ejercicioRequest.observacion()));
            delDia.combinarConAnterior(combinado(ejercicioRequest, orden));
            delDia.configurarCircuito(Boolean.TRUE.equals(ejercicioRequest.circuito()), ejercicioRequest.vueltas());
            orden++;
            for (CrearPlantillaRequest.Serie serie : ejercicioRequest.series()) {
                agregarSerie(delDia, serie, cargados);
            }
        }
    }

    // Reglas de circuito (decisión 153): vueltas solo en circuito, nunca
    // combinado con el anterior y como máximo una serie por ejercicio dentro
    // del circuito. Devuelve si este ejercicio queda dentro de un circuito.
    static boolean validarCircuito(CrearPlantillaRequest.Ejercicio request, int orden, boolean anteriorEnCircuito) {
        boolean esCircuito = Boolean.TRUE.equals(request.circuito());
        Integer vueltas = request.vueltas();
        if (vueltas != null && !esCircuito) {
            throw new DatosInvalidosException("Solo un circuito lleva vueltas.");
        }
        if (vueltas != null && vueltas < 1) {
            throw new DatosInvalidosException("Las vueltas del circuito deben ser al menos 1.");
        }
        if (esCircuito && Boolean.TRUE.equals(request.combinadoConAnterior())) {
            throw new DatosInvalidosException(
                    "El circuito se marca en el primer ejercicio del bloque, no en uno combinado con el anterior.");
        }
        boolean enCircuito = esCircuito || (combinado(request, orden) && anteriorEnCircuito);
        if (enCircuito && request.series().size() > 1) {
            throw new DatosInvalidosException(UNA_SERIE_CIRCUITO);
        }
        return enCircuito;
    }

    // El ejercicio va combinado con el anterior si lo pide y no es el primero
    // del día (decisión 121). También lo usa la edición del plan asignado.
    static boolean combinado(CrearPlantillaRequest.Ejercicio request, int orden) {
        return orden > 1 && Boolean.TRUE.equals(request.combinadoConAnterior());
    }

    // Agrega la serie al final del ejercicio, después de validarla.
    void agregarSerie(PlantillaEjercicio delDia, CrearPlantillaRequest.Serie serie, Map<Integer, Ejercicio> cargados) {
        validar(serie);
        delDia.agregarSerie(delDia.getSeries().size() + 1, serie.tipoCarga(), serie.repeticiones(),
                serie.repeticionesParte2(), serie.segundos(), Boolean.TRUE.equals(serie.alMaximo()),
                serie.porcentaje(), serie.kilos(), base(delDia, serie, cargados));
    }

    // Ejercicio del que toma el RM una serie en %: si no llega en el cuerpo, usa
    // el rmBase del ejercicio del día (validando que esté activo) o el mismo
    // ejercicio (decisiones 27 y 137). En los otros tipos de carga, null.
    Ejercicio base(PlantillaEjercicio delDia, CrearPlantillaRequest.Serie serie, Map<Integer, Ejercicio> cargados) {
        if (serie.tipoCarga() != TipoCarga.PORCENTAJE_RM) {
            return null;
        }
        return serie.ejercicioBaseId() == null
                ? basePorDefecto(delDia.getEjercicio())
                : ejercicio(serie.ejercicioBaseId(), cargados);
    }

    static Ejercicio basePorDefecto(Ejercicio delDia) {
        return delDia.getRmBase() == null ? delDia : activo(delDia.getRmBase());
    }

    static Ejercicio baseAlReemplazar(Ejercicio nuevo) {
        return nuevo.getRmBase() != null && nuevo.getRmBase().isActivo() ? nuevo.getRmBase() : nuevo;
    }

    // Reglas entre campos de una serie; los rangos los valida Bean Validation.
    static void validar(CrearPlantillaRequest.Serie serie) {
        boolean alMaximo = Boolean.TRUE.equals(serie.alMaximo());
        int modos = (serie.repeticiones() != null ? 1 : 0)
                + (serie.segundos() != null ? 1 : 0)
                + (alMaximo ? 1 : 0);
        if (modos != 1) {
            throw new DatosInvalidosException(
                    "Cada serie lleva repeticiones, segundos o al máximo, uno solo.");
        }
        if (serie.repeticionesParte2() != null && serie.repeticiones() == null) {
            throw new DatosInvalidosException("repeticionesParte2 va solo junto con repeticiones.");
        }
        switch (serie.tipoCarga()) {
            case PORCENTAJE_RM -> {
                if (serie.porcentaje() == null) {
                    throw new DatosInvalidosException("Una serie en % del RM necesita el porcentaje.");
                }
                if (serie.kilos() != null) {
                    throw new DatosInvalidosException("Una serie en % del RM no lleva kilos.");
                }
            }
            case KILOS_FIJOS -> {
                if (serie.kilos() == null) {
                    throw new DatosInvalidosException("Una serie de kilos fijos necesita los kilos.");
                }
                if (serie.porcentaje() != null || serie.ejercicioBaseId() != null) {
                    throw new DatosInvalidosException(
                            "Una serie de kilos fijos no lleva porcentaje ni ejercicio base.");
                }
            }
            case SIN_CARGA -> {
                if (serie.porcentaje() != null || serie.kilos() != null || serie.ejercicioBaseId() != null) {
                    throw new DatosInvalidosException(
                            "Una serie sin carga no lleva porcentaje, kilos ni ejercicio base.");
                }
            }
        }
    }

    // Ejercicio que llega en el cuerpo (del día o base): inexistente, 404;
    // desactivado, 409 (decisiones 21 y 80).
    Ejercicio ejercicio(int id, Map<Integer, Ejercicio> cargados) {
        Ejercicio ejercicio = cargados.get(id);
        if (ejercicio == null) {
            ejercicio = activo(ejercicios.findById(id)
                    .orElseThrow(() -> new RecursoNoEncontradoException("Ejercicio no encontrado")));
            cargados.put(id, ejercicio);
        }
        return ejercicio;
    }

    // Un ejercicio desactivado no se agrega a plantillas ni planes (decisión 21).
    // También lo usan la edición del plan asignado y la asignación.
    static Ejercicio activo(Ejercicio ejercicio) {
        if (!ejercicio.isActivo()) {
            throw new ConflictoException("El ejercicio " + ejercicio.getNombre() + " está desactivado.");
        }
        return ejercicio;
    }

    // Sin espacios alrededor; vacío = null.
    static String limpiar(String texto) {
        if (texto == null || texto.isBlank()) {
            return null;
        }
        return texto.trim();
    }

    private static AccesoDenegadoException sinAcceso() {
        return new AccesoDenegadoException("No tenés acceso a esta plantilla");
    }
}
