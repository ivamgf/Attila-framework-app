package br.ufsc.egc.attila.domain.model;

import static br.ufsc.egc.attila.domain.model.ChecklistType.ASSISTIVE_APPROACH;
import static br.ufsc.egc.attila.domain.model.ChecklistType.USER_TEST;
import static br.ufsc.egc.attila.domain.model.ChecklistType.VIRTUAL_WORLD;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Catálogo das Heurísticas de Acessibilidade para o Metaverso (framework Attila).
 *
 * <p>A categoria Texto reproduz o checklist oficial (13 critérios com perguntas por tipo
 * de checklist). As demais categorias vêm das classes de problemas identificadas na
 * revisão de literatura da tese, mais subcategorias complementares. O número de
 * critérios por categoria é o que reproduz os índices publicados na tese
 * (ex.: vídeo 7, imagens 3, cores 2, artefatos 3D 20, cena 20).</p>
 */
public final class CriteriaCatalog {

    private static final CriteriaCatalog DEFAULT = build();

    private final Map<Category, List<Criterion>> byCategory;
    private final Map<String, Criterion> byCode;

    private CriteriaCatalog(Map<Category, List<Criterion>> byCategory) {
        Map<Category, List<Criterion>> copy = new EnumMap<>(Category.class);
        Map<String, Criterion> codes = new LinkedHashMap<>();
        byCategory.forEach((cat, list) -> {
            copy.put(cat, List.copyOf(list));
            list.forEach(c -> {
                if (codes.put(c.code(), c) != null) {
                    throw new IllegalStateException("Código de critério duplicado: " + c.code());
                }
            });
        });
        this.byCategory = Collections.unmodifiableMap(copy);
        this.byCode = Collections.unmodifiableMap(codes);
    }

    public static CriteriaCatalog standard() {
        return DEFAULT;
    }

    public List<Criterion> criteria(Category category) {
        return byCategory.getOrDefault(category, List.of());
    }

    public List<Criterion> all() {
        return List.copyOf(byCode.values());
    }

    public Optional<Criterion> find(String code) {
        return Optional.ofNullable(byCode.get(code));
    }

    public int size() {
        return byCode.size();
    }

    // ------------------------------------------------------------------ construção

    private static CriteriaCatalog build() {
        Map<Category, List<Criterion>> m = new EnumMap<>(Category.class);
        m.put(Category.TEXT, text());
        m.put(Category.AUDIO, simple(Category.AUDIO, new String[][]{
                {"Fornecer fala", "O conteúdo textual e as interações são acompanhados de fala sintetizada ou gravada."},
                {"Texto (legenda) para fala", "Textos e legendas podem ser convertidos em fala (text-to-speech) sob demanda."},
                {"Descrição de áudio", "Elementos visuais relevantes possuem audiodescrição."},
                {"Controle por voz", "O usuário pode controlar o ambiente e a interface por comandos de voz."},
                {"Áudio binaural", "O som é espacializado (binaural/3D), indicando a posição das fontes sonoras."},
                {"Áudio para navegação", "Pistas sonoras orientam a navegação e a localização no ambiente."},
                {"Ativação por voz", "Recursos de acessibilidade podem ser ativados por voz."},
        }, new String[][]{
                {"Controle de volume independente", "O volume de fala, efeitos e música pode ser ajustado separadamente."},
        }));
        m.put(Category.VIDEO, simple(Category.VIDEO, new String[][]{
                {"Texto alternativo", "Os vídeos possuem texto alternativo descrevendo seu conteúdo."},
                {"Controles para reprodução e pausa", "Há controles acessíveis para reproduzir, pausar e parar os vídeos."},
                {"Legendas", "Os vídeos possuem legendas sincronizadas."},
                {"Zoom", "É possível ampliar o vídeo."},
                {"Redimensionamento", "O vídeo pode ser redimensionado sem perda de conteúdo."},
        }, new String[][]{
                {"Audiodescrição do vídeo", "O vídeo oferece faixa de audiodescrição."},
                {"Controle de velocidade", "A velocidade de reprodução pode ser ajustada."},
        }));
        m.put(Category.IMAGE, simple(Category.IMAGE, new String[][]{
                {"Texto alternativo", "As imagens possuem texto alternativo equivalente."},
                {"Zoom", "É possível ampliar as imagens."},
                {"Redimensionamento", "As imagens podem ser redimensionadas sem perda de informação."},
        }, new String[0][]));
        m.put(Category.COLOR, simple(Category.COLOR, new String[][]{
                {"Inversão de cores", "O ambiente permite inverter as cores da cena e da interface."},
                {"Ferramenta de recoloração", "Há ferramenta de recoloração (ex.: filtros para daltonismo)."},
        }, new String[0][]));
        m.put(Category.ARTIFACT_3D, simple(Category.ARTIFACT_3D, new String[][]{
                {"Modelagem semântica", "Os artefatos 3D possuem modelagem semântica (nomes, papéis e relações)."},
                {"Metadados", "Os artefatos possuem metadados descritivos (taxonomia Attila Assets Metaverse)."},
                {"Mostrar objetos fora do campo visual", "O sistema indica objetos relevantes fora do campo visual."},
                {"Guia", "Há guias visuais ou sonoros que conduzem até os artefatos."},
                {"Medição de profundidade", "É possível perceber ou medir a profundidade e a distância dos artefatos."},
                {"Alterar brilho", "O brilho dos artefatos pode ser ajustado."},
                {"Destaque", "Os artefatos podem ser destacados (highlight)."},
                {"Reconhecimento de objetos", "O sistema reconhece e anuncia os objetos."},
                {"Alteração de cores", "As cores dos artefatos podem ser alteradas."},
                {"Realce de borda", "As bordas dos artefatos podem ser realçadas (edge enhancement)."},
                {"Espessura de linha", "A espessura das linhas e contornos pode ser ajustada."},
                {"Ampliar visualização", "É possível ampliar a visualização do artefato (magnificação)."},
                {"Alterar contraste", "O contraste dos artefatos pode ser ajustado."},
                {"Delinear", "Os artefatos podem ser delineados (outline) para destacar sua forma."},
                {"Detecção dinâmica", "Objetos em movimento são detectados e sinalizados."},
                {"Sobrecarga cognitiva", "O artefato evita sobrecarga cognitiva (informação dosada e organizada)."},
        }, new String[][]{
                {"Descrição sonora do artefato", "O artefato possui descrição sonora sob demanda."},
                {"Escala ajustável", "A escala do artefato pode ser aumentada ou reduzida."},
                {"Manipulação do artefato", "O artefato pode ser rotacionado e manipulado de forma acessível."},
                {"Feedback háptico", "A interação com o artefato fornece retorno háptico (vibração)."},
        }));
        m.put(Category.SCENE, simple(Category.SCENE, new String[][]{
                {"Busca visual", "Há apoio à busca visual de elementos na cena."},
                {"Ver coisas à distância", "É possível enxergar elementos distantes (aproximação ou telescópio)."},
                {"Guia", "Há guias que orientam o percurso na cena."},
                {"Legendas", "Falas e sons da cena possuem legendas."},
                {"Medição de profundidade", "É possível perceber ou medir distâncias na cena."},
                {"Aplicativos assistivos", "A cena é compatível com aplicativos assistivos (leitores de tela, lupas)."},
                {"Lentes", "Há lentes de aumento ou filtros configuráveis na cena."},
                {"Inversão de cores", "As cores da cena podem ser invertidas."},
                {"Ampliação do ambiente", "O ambiente inteiro pode ser ampliado."},
                {"Propriocepção", "O usuário percebe a posição do próprio avatar e do corpo na cena."},
                {"Ajuste de brilho", "O brilho da cena pode ser ajustado."},
                {"Agente inteligente", "Um agente inteligente auxilia o usuário na cena."},
                {"Fornecer menu", "Há menu acessível com as funções da cena."},
                {"Assistente de voz", "Um assistente de voz descreve e responde sobre a cena."},
                {"Mapeamento", "A cena possui mapa ou mapeamento navegável dos espaços."},
                {"Efeitos de iluminação", "Os efeitos de iluminação podem ser reduzidos ou ajustados."},
                {"Orientação", "O sistema informa a orientação (direção) do usuário na cena."},
        }, new String[][]{
                {"Bengala virtual", "Há bengala virtual com retorno háptico e sonoro para explorar a cena."},
                {"Locomoção acessível", "A locomoção pode ser feita por teleporte ou modos que evitam desconforto."},
                {"Pontos de referência sonoros", "Pontos de referência emitem sons para facilitar a orientação."},
        }));
        return new CriteriaCatalog(m);
    }

    private static List<Criterion> simple(Category cat, String[][] main, String[][] complementary) {
        List<Criterion> list = new ArrayList<>();
        int n = 1;
        for (String[] c : main) {
            list.add(new Criterion(code(cat, n++), cat, c[0], c[1], false, null));
        }
        for (String[] c : complementary) {
            list.add(new Criterion(code(cat, n++), cat, c[0], c[1], true, null));
        }
        return list;
    }

    private static String code(Category cat, int n) {
        return "%s-%02d".formatted(cat.prefix(), n);
    }

    /** Categoria Texto: critérios e perguntas do checklist oficial. */
    private static List<Criterion> text() {
        String[][] rows = {
                {"Possibilidade de inversão de cores",
                        "Permite inverter as cores entre o fundo e o texto (texto claro sobre fundo escuro e vice-versa).",
                        "A solução analisada oferece funcionalidade para inverter as cores entre texto e fundo, como em combinações de fundo escuro com texto claro e vice-versa?",
                        "O ambiente ou asset permite inverter as cores do texto e fundo (por exemplo, texto claro em fundo escuro e vice-versa)?"},
                {"Espaçamento adequado entre palavras e linhas",
                        "Possibilita configurar o espaçamento entre palavras e entre linhas, favorecendo a leitura.",
                        "Há suporte para configurar o espaçamento entre palavras e linhas, de modo a favorecer a legibilidade e a organização visual do texto?",
                        "É possível ajustar o espaçamento entre palavras e linhas nos textos exibidos no ambiente?"},
                {"Diversidade de fontes",
                        "Oferece diferentes tipos de fonte, incluindo fontes acessíveis (OpenDyslexic, Arial, Verdana).",
                        "O recurso permite o uso de diferentes tipos de fontes, incluindo aquelas projetadas para acessibilidade, como OpenDyslexic, Arial ou Verdana?",
                        "O ambiente/asset utiliza ou permite configurar fontes acessíveis nos textos apresentados?"},
                {"Possibilidade de controle e navegação pelo usuário",
                        "Permite que o usuário personalize a navegação textual e controle como interage com os conteúdos.",
                        "Existem ferramentas para disponibilizar controles de navegação textual de forma personalizada?",
                        "O usuário pode controlar a forma como os textos são exibidos ou interagir com eles livremente?"},
                {"Existência de contraste de cor",
                        "Assegura contraste visual adequado entre texto e fundo.",
                        "A tecnologia empregada garante contraste adequado entre o texto e o plano de fundo, contribuindo para uma leitura mais eficiente?",
                        "O ambiente garante contraste de cor suficiente entre texto e fundo?"},
                {"Possibilidade de ajuste do layout",
                        "Permite reorganizar a posição, o alinhamento e o agrupamento dos elementos textuais.",
                        "Existe flexibilidade para reorganizar visualmente os elementos textuais, permitindo adaptações no layout conforme a necessidade do usuário?",
                        "Os textos podem ser reposicionados ou reorganizados conforme a necessidade do usuário?"},
                {"Ajuste de aparência do texto",
                        "Permite modificar tamanho, tipo, estilo e peso do texto.",
                        "É possível modificar aspectos visuais do texto, como tamanho, estilo da fonte e espaçamento, diretamente por meio da interface ou configuração oferecida?",
                        "O ambiente ou artefato permite configurar a aparência visual do texto (tamanho, estilo, etc.)?"},
                {"Fundo de texto ajustável",
                        "Possibilita alterar a cor e/ou a opacidade do fundo onde o texto está inserido.",
                        "A proposta inclui a possibilidade de alterar a cor ou a opacidade do fundo onde o texto está inserido, otimizando o contraste e o foco?",
                        "O fundo sobre o qual os textos são exibidos pode ser ajustado (cor, opacidade)?"},
                {"Controle do tamanho da fonte",
                        "Permite aumentar ou diminuir o tamanho da fonte.",
                        "Há ferramentas que possibilitam ao usuário ampliar ou reduzir o tamanho da fonte conforme suas necessidades visuais?",
                        "É possível modificar o tamanho da fonte do texto nos objetos e interfaces do metaverso?"},
                {"Cor da fonte",
                        "Permite a personalização da cor do texto.",
                        "A ferramenta permite a escolha da cor do texto, de forma a atender preferências visuais ou condições específicas de leitura?",
                        "É possível alterar a cor da fonte nos textos exibidos?"},
                {"Uso de texto branco e fundo preto / texto amarelo e fundo azul / fundo branco",
                        "Oferece combinações predefinidas de alto contraste.",
                        "São disponibilizadas combinações predefinidas de alto contraste, como texto branco sobre fundo preto, texto amarelo sobre fundo azul ou texto escuro sobre fundo branco, para diferentes perfis de usuários?",
                        "O ambiente ou objeto oferece opções de contraste alto predefinidas (ex: texto branco sobre fundo preto)?"},
                {"Controle da espessura do contorno",
                        "Possibilita ajustar a espessura do contorno das letras.",
                        "O sistema oferece a funcionalidade de ajustar a espessura dos contornos das letras, contribuindo para uma melhor definição visual dos caracteres?",
                        "É possível modificar a espessura do contorno das letras para melhorar a visibilidade?"},
                {"Cor do contorno",
                        "Permite modificar a cor do contorno do texto para garantir contraste com o fundo.",
                        "É possível configurar a cor dos contornos do texto para assegurar contraste e legibilidade em diferentes fundos e contextos visuais?",
                        "É possível personalizar a cor do contorno dos textos exibidos?"},
        };
        List<Criterion> list = new ArrayList<>();
        int n = 1;
        for (String[] r : rows) {
            Map<ChecklistType, String> q = new EnumMap<>(ChecklistType.class);
            q.put(ASSISTIVE_APPROACH, r[2]);
            q.put(VIRTUAL_WORLD, r[3]);
            q.put(USER_TEST, r[3]);
            list.add(new Criterion(code(Category.TEXT, n++), Category.TEXT, r[0], r[1], false, q));
        }
        return list;
    }
}
