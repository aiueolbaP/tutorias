package com.flores.tutorias.controller;

import com.flores.tutorias.dto.FiltroCatalogo;
import com.flores.tutorias.matchmaking.MatchmakingService;
import com.flores.tutorias.matchmaking.ModoMatch;
import com.flores.tutorias.service.CatalogoService;
import com.flores.tutorias.service.TagService;
import com.flores.tutorias.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.security.Principal;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Controller
@RequestMapping("/catalogo")
@RequiredArgsConstructor
public class CatalogoController {

    private final CatalogoService catalogoService;
    private final MatchmakingService matchmakingService;
    private final UsuarioService usuarioService;
    private final TagService tagService;

    @GetMapping
    public String pagina(Principal principal, Model model) {
        model.addAttribute("tags", tagService.listar());
        cargar(model, principal, new FiltroCatalogo("", Set.of(), false));
        return "catalogo";
    }

    // lo que pide HTMX al escribir o marcar filtros: devuelve solo la lista de tarjetas
    //q es el query de filtro, el listado de tags y si está mostrando todas o no, además de principal
    @GetMapping("/resultados")
    public String resultados(@RequestParam(defaultValue = "") String q,
                             @RequestParam(name = "tags", required = false) List<Long> tags,
                             @RequestParam(defaultValue = "false") boolean todas,
                             Principal principal, Model model) {
        //si q tiene mas de 100 caracteres agarra los primeros 100, sino agarra todo q
        String texto = q.length() > 100 ? q.substring(0, 100) : q;

        //le manda el query, si tags es null nd, si no es null le manda un set de los tags
        //y false para todas xq se está filtrando
        cargar(model, principal, new FiltroCatalogo(texto, tags == null ? Set.of() : new HashSet<>(tags), todas));
        return "fragments/resultados :: resultados";
    }

    // Panel "Sugerir en mis horas libres" (modo ESTRICTO: descarta lo que no encaja)
    @GetMapping("/sugerencias")
    public String sugerencias(@RequestParam(defaultValue = "false") boolean todas,
                              Principal principal, Model model) {
        Long uid = usuarioService.idDe(principal.getName());
        model.addAttribute("resultado", matchmakingService.sugerir(uid, ModoMatch.ESTRICTO, !todas));
        return "fragments/sugerencias :: panel";
    }

    // Bloque del home (modo PRIORIZAR, tope 6 tarjetas)
    @GetMapping("/recomendaciones")
    public String recomendaciones(Principal principal, Model model) {
        Long uid = usuarioService.idDe(principal.getName());
        model.addAttribute("resultado", matchmakingService.sugerir(uid, ModoMatch.PRIORIZAR, true).limitar(6));
        return "fragments/recomendaciones :: bloque";
    }

    //obtiene y manda al modelo "r" que es un ResultadoCatalogo, contiene las tutorias filtradas
    //si se está filtrando por materias del usuario y el listado de sus materias
    private void cargar(Model model, Principal principal, FiltroCatalogo filtro) {
        //principal guarda la sesion del usuario autenticado, le saca el id y aplica el filtro
        model.addAttribute("r", catalogoService.catalogo(usuarioService.idDe(principal.getName()), filtro));
    }
}