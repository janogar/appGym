# Acuerdos adelantados

Lo acordado con el usuario para tareas que todavía no están en `NEXT_ACTION.md`. Al pasar una tarea a `NEXT_ACTION.md`, el cierre mueve su sección y la borra de acá.

## T43. API: refresh token en cookie — acordado el 2026-11-28

Sobre la decisión 88 (tokens en el navegador).

1. **Nombre de la cookie:** `refresh_token`. `__Host-` no sirve porque exige `Path=/`.
2. **Dónde se arma:** una clase nueva `controller/RefreshTokenCookie` arma la cookie y la que la borra, con `ResponseCookie`. `LoginService` devuelve un record interno `Sesion(LoginResponse respuesta, String refreshToken)`; el controller pone el token en la cookie y devuelve solo `respuesta`. Los servicios no reciben `HttpServletResponse`.
3. **DTOs:** `LoginResponse` pasa a `{accessToken, tipo, expiraEn}`. Se borra `RefreshTokenRequest`. `refresh` y `logout` no leen el cuerpo: si llega uno con `refreshToken`, se ignora (no da 400).
4. **Reglas por endpoint** (rotación, reutilización y revocación quedan igual):

   | Endpoint | Cookie de entrada | Respuesta |
   |---|---|---|
   | `POST /api/auth/login` | — | 200 + `Set-Cookie` nueva |
   | `POST /api/auth/refresh` | `refresh_token` | 200 + cookie rotada. Sin cookie, o con una inválida, vencida o reutilizada: 401 con el mismo mensaje de hoy y la cookie borrada (`Max-Age=0`) |
   | `POST /api/auth/logout` | `refresh_token` (opcional) | 204 siempre, y siempre borra la cookie |
   | `POST /api/yo/password` | — | 200 + cookie nueva (sirve aunque la cookie use `Path=/api/auth`) |
   | `POST /api/usuarios/{id}/reset-password` | — | Sin cambios, sin cookie |

5. **`Secure`:** siempre, sin propiedad para apagarlo. Chrome y Firefox aceptan cookies `Secure` en `http://localhost`.
6. **Swagger:** se actualizan las descripciones de login, refresh, logout y `yo/password`, y se documenta el header `Set-Cookie` en sus `@ApiResponse`. La cookie no se declara como parámetro (`@Parameter(in = COOKIE)`), para que no entre en los tipos de T44.
7. **Tests:**
   - Se adaptan `AuthControllerTest`, `PasswordControllerTest`, `BloqueoControllerTest` y los casos de `UsuarioControllerTest` que leen `refreshToken` del cuerpo. Un helper en `ApiTest` saca la cookie de la respuesta. Los tests unitarios de servicios solo cambian en lo que toque `Sesion`.
   - Casos nuevos:
     - los atributos exactos de la cookie (`HttpOnly`, `Secure`, `SameSite=Strict`, `Path=/api/auth`, `Max-Age=604800`);
     - el cuerpo no trae `refreshToken`, en login, refresh y `yo/password`;
     - el refresh con la cookie rota (la nueva sirve y la vieja da 401);
     - reutilizar una cookie revoca todas las del usuario;
     - el refresh sin cookie da 401;
     - el refresh con el formato viejo (token solo en el cuerpo) da 401;
     - el logout por cookie revoca el token y devuelve la cookie borrada, y el logout sin cookie da 204.
8. **Terminado cuando:**
   - Se cumple lo de `CURRENT_STATE.md`.
   - `./mvnw test` está en verde.
   - `PROJECT_MAP.md` está al día: los DTOs, los endpoints de auth y `AuthControllerTest`.

### Decisión nueva

92. **Detalle de la cookie del refresh token.** La cookie se llama `refresh_token`, siempre lleva `Secure` y la arma `controller/RefreshTokenCookie` con `ResponseCookie`; `LoginService` devuelve el token aparte de `LoginResponse`. `refresh` y `logout` ignoran el cuerpo. Un `refresh` que da 401 y todo `logout` devuelven la cookie borrada (`Max-Age=0`, misma ruta). El reset del ADMIN no toca cookies. Swagger documenta `Set-Cookie` sin declarar la cookie como parámetro. Amplía la decisión 88. Aplicada en T43.
