package br.ufsc.egc.attila.infrastructure.io;

import br.ufsc.egc.attila.application.ReportData;
import br.ufsc.egc.attila.domain.exception.DomainException;
import br.ufsc.egc.attila.domain.model.Category;
import br.ufsc.egc.attila.domain.model.ChecklistType;
import br.ufsc.egc.attila.domain.model.Participant;
import br.ufsc.egc.attila.domain.model.VisionCondition;
import br.ufsc.egc.attila.domain.repository.EvaluationRow;
import br.ufsc.egc.attila.domain.scoring.EvaluationReport;
import br.ufsc.egc.attila.domain.scoring.PhaseResult;
import br.ufsc.egc.attila.domain.scoring.Recommendation;
import com.lowagie.text.Chunk;
import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfWriter;
import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Gera os relatórios em PDF (RF06): relatório final de uma avaliação e listagem. */
public final class PdfReportWriter {

    private static final Color BRAND = new Color(0x01, 0x9B, 0xCD);
    private static final Color ORANGE = new Color(0xFE, 0x7D, 0x05);
    private static final Color HEADER_BG = new Color(0xF8, 0xF9, 0xFA);
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm")
            .withZone(ZoneId.systemDefault());

    private final Font title = new Font(Font.HELVETICA, 18, Font.BOLD, Color.BLACK);
    private final Font h2 = new Font(Font.HELVETICA, 13, Font.BOLD, new Color(0x21, 0x25, 0x29));
    private final Font body = new Font(Font.HELVETICA, 10, Font.NORMAL, Color.BLACK);
    private final Font small = new Font(Font.HELVETICA, 8, Font.NORMAL, new Color(0x45, 0x4D, 0x50));
    private final Font bold = new Font(Font.HELVETICA, 10, Font.BOLD, Color.BLACK);

    /** Relatório final da avaliação (fase 5 do framework Attila). */
    public void writeReport(ReportData d, Path target) {
        write(target, doc -> {
            EvaluationReport r = d.report();
            header(doc, "Relatório de Acessibilidade — Framework Attila");
            doc.add(new Paragraph(d.evaluation().title(), h2));
            keyValues(doc, List.of(
                    "Virtual world", d.world() == null ? "—" : d.world().name() + " (" + d.world().platform() + ")",
                    "Ferramenta assistiva", d.approach() == null ? "—" : d.approach().name(),
                    "Avaliador(a)", nz(d.evaluation().evaluator()),
                    "Situação", d.evaluation().status().label(),
                    "Atualizada em", d.evaluation().updatedAt() == null ? "—" : DATE.format(d.evaluation().updatedAt())));

            section(doc, "Índice geral de acessibilidade");
            Paragraph g = new Paragraph();
            g.add(new Chunk(pct(r.generalPercent()), new Font(Font.HELVETICA, 26, Font.BOLD, BRAND)));
            g.add(new Chunk("   " + r.level().label() + (r.meetsMinimum() ? " — atinge" : " — abaixo do")
                    + " patamar mínimo recomendado de 80%", body));
            doc.add(g);
            if (!r.isComplete()) {
                doc.add(new Paragraph("Atenção: nem todas as fases têm dados; o índice considera só as fases avaliadas.", small));
            }

            section(doc, "Resultados por fase e categoria");
            PdfPTable t = table(new float[]{3, 2, 2, 2});
            headerRow(t, "Categoria", "Ferramentas assistivas", "Virtual world", "Testes com usuários");
            for (Category c : Category.values()) {
                t.addCell(cell(c.label(), body));
                for (ChecklistType type : ChecklistType.values()) {
                    PhaseResult p = r.phase(type).orElseThrow();
                    t.addCell(cell(p.hasData() ? pct(p.category(c).orElseThrow().percent()) : "—", body, Element.ALIGN_RIGHT));
                }
            }
            t.addCell(cell("Total da fase", bold));
            for (ChecklistType type : ChecklistType.values()) {
                PhaseResult p = r.phase(type).orElseThrow();
                t.addCell(cell(p.hasData() ? pct(p.percent()) : "—", bold, Element.ALIGN_RIGHT));
            }
            doc.add(t);

            section(doc, "Mapeamento do Virtual World");
            if (d.world() != null) {
                keyValues(doc, List.of("Plataforma", nz(d.world().platform()), "Endereço", nz(d.world().url()),
                        "Contexto de aprendizagem", nz(d.world().learningContext()),
                        "Descrição", nz(d.world().description())));
            }
            doc.add(new Paragraph("Inventário: " + d.assets().size() + " elemento(s).", body));
            if (!d.assets().isEmpty()) {
                PdfPTable a = table(new float[]{3, 2, 4});
                headerRow(a, "Elemento", "Tipo", "Texto alternativo");
                d.assets().forEach(x -> {
                    a.addCell(cell(x.name(), body));
                    a.addCell(cell(x.type().label(), body));
                    a.addCell(cell(nz(x.altText()), body));
                });
                doc.add(a);
            }

            section(doc, "Participantes dos testes");
            if (d.participants().isEmpty()) {
                doc.add(new Paragraph("Nenhum participante registrado.", body));
            } else {
                Map<VisionCondition, Integer> dist = new EnumMap<>(VisionCondition.class);
                for (Participant p : d.participants()) {
                    dist.merge(p.condition(), 1, Integer::sum);
                }
                PdfPTable pt = table(new float[]{5, 1, 1});
                headerRow(pt, "Condição visual", "Qtd.", "%");
                dist.forEach((k, v) -> {
                    pt.addCell(cell(k.label(), body));
                    pt.addCell(cell(String.valueOf(v), body, Element.ALIGN_RIGHT));
                    pt.addCell(cell(pct(v * 100.0 / d.participants().size()), body, Element.ALIGN_RIGHT));
                });
                doc.add(pt);
            }

            section(doc, "Recomendações");
            if (r.recommendations().isEmpty()) {
                doc.add(new Paragraph("Nenhum critério abaixo do esperado.", body));
            } else {
                PdfPTable rt = table(new float[]{1.2f, 1.2f, 6});
                headerRow(rt, "Critério", "Prioridade", "Recomendação");
                for (Recommendation rec : r.recommendations()) {
                    rt.addCell(cell(rec.criterion().code(), body));
                    rt.addCell(cell(rec.priority().label(), body));
                    rt.addCell(cell(rec.text(), body));
                }
                doc.add(rt);
            }
            if (d.evaluation().recommendations() != null) {
                section(doc, "Conclusões do avaliador");
                doc.add(new Paragraph(d.evaluation().recommendations(), body));
            }
        });
    }

    /** Listagem de avaliações (todas ou filtradas). */
    public void writeList(List<EvaluationRow> rows, Path target) {
        write(target, doc -> {
            header(doc, "Avaliações de acessibilidade");
            doc.add(new Paragraph(rows.size() + " registro(s).", small));
            PdfPTable t = table(new float[]{4, 3, 3, 2, 2});
            headerRow(t, "Título", "Virtual world", "Avaliador(a)", "Situação", "Atualizada");
            for (EvaluationRow r : rows) {
                t.addCell(cell(r.title(), body));
                t.addCell(cell(r.virtualWorldName(), body));
                t.addCell(cell(nz(r.evaluator()), body));
                t.addCell(cell(r.status().label(), body));
                t.addCell(cell(r.updatedAt() == null ? "—" : DATE.format(r.updatedAt()), body));
            }
            doc.add(t);
        });
    }

    // ------------------------------------------------------------------ auxiliares

    private interface Body {
        void write(Document doc) throws DocumentException;
    }

    private void write(Path target, Body body) {
        Document doc = new Document(PageSize.A4, 40, 40, 40, 40);
        try (OutputStream out = Files.newOutputStream(target)) {
            PdfWriter.getInstance(doc, out);
            doc.addTitle("Relatório Attila");
            doc.addCreator("Attila Framework App");
            doc.open();
            body.write(doc);
            doc.close();
        } catch (IOException | DocumentException e) {
            throw new DomainException("error.export", "Falha ao gerar o PDF: " + e.getMessage(), e);
        }
    }

    private void header(Document doc, String text) throws DocumentException {
        PdfPTable bar = new PdfPTable(1);
        bar.setWidthPercentage(100);
        PdfPCell c = new PdfPCell(new Phrase("ATTILA", new Font(Font.HELVETICA, 16, Font.BOLD, Color.BLACK)));
        c.setBorder(PdfPCell.TOP | PdfPCell.BOTTOM);
        c.setBorderColor(ORANGE);
        c.setBorderWidthTop(3);
        c.setBorderWidthBottom(3);
        c.setPaddingBottom(6);
        bar.addCell(c);
        doc.add(bar);
        Paragraph p = new Paragraph(text, title);
        p.setSpacingBefore(8);
        doc.add(p);
        doc.add(new Paragraph("Gerado em " + DATE.format(java.time.Instant.now()) + " — Attila Framework App", small));
    }

    private void section(Document doc, String text) throws DocumentException {
        Paragraph p = new Paragraph(text, h2);
        p.setSpacingBefore(12);
        p.setSpacingAfter(4);
        doc.add(p);
    }

    private void keyValues(Document doc, List<String> kv) throws DocumentException {
        PdfPTable t = table(new float[]{2, 6});
        for (int i = 0; i + 1 < kv.size(); i += 2) {
            t.addCell(cell(kv.get(i), bold));
            t.addCell(cell(kv.get(i + 1), body));
        }
        doc.add(t);
    }

    private static PdfPTable table(float[] widths) {
        PdfPTable t = new PdfPTable(widths);
        t.setWidthPercentage(100);
        t.setSpacingBefore(4);
        t.setHeaderRows(0);
        return t;
    }

    private void headerRow(PdfPTable t, String... titles) {
        for (String s : titles) {
            PdfPCell c = cell(s, bold);
            c.setBackgroundColor(HEADER_BG);
            t.addCell(c);
        }
        t.setHeaderRows(1);
    }

    private static PdfPCell cell(String text, Font font) {
        return cell(text, font, Element.ALIGN_LEFT);
    }

    private static PdfPCell cell(String text, Font font, int align) {
        PdfPCell c = new PdfPCell(new Phrase(text == null ? "" : text, font));
        c.setHorizontalAlignment(align);
        c.setPadding(4);
        c.setBorderColor(new Color(0xD3, 0xD3, 0xD3));
        return c;
    }

    private static String nz(String s) {
        return s == null || s.isBlank() ? "—" : s;
    }

    public static String pct(double v) {
        return String.format(Locale.forLanguageTag("pt-BR"), "%.2f%%", v);
    }
}
