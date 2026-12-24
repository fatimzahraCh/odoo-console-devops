package ma.emsi.odooassistant.service.impl;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;

import ma.emsi.odooassistant.dto.report.ReportResponse;
import ma.emsi.odooassistant.entity.Role;
import ma.emsi.odooassistant.odoo.exception.OdooModelNotFoundException;
import ma.emsi.odooassistant.security.CurrentUser;
import ma.emsi.odooassistant.security.CurrentUserProvider;

class OdooRapportsTest {

    private static final DateTimeFormatter FORMAT_ODOO = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final FauxOdoo odoo = new FauxOdoo();
    private CurrentUser utilisateur = new CurrentUser(1L, Role.ADMIN, null);
    private final OdooQueryServiceImpl service = new OdooQueryServiceImpl(odoo, new CurrentUserProvider(null) {
        @Override
        public CurrentUser current() {
            return utilisateur;
        }
    });

    private static Map<String, Object> ligne(Object... clesEtValeurs) {
        Map<String, Object> ligne = new LinkedHashMap<>();
        for (int i = 0; i < clesEtValeurs.length; i += 2) {
            ligne.put((String) clesEtValeurs[i], clesEtValeurs[i + 1]);
        }
        return ligne;
    }

    private static String ilYA(int jours) {
        return LocalDate.now().minusDays(jours).atStartOfDay().format(FORMAT_ODOO);
    }

    private static Object indicateur(ReportResponse rapport, String nom) {
        return rapport.rows().stream()
                .filter(r -> nom.equals(r.get("metric")))
                .findFirst()
                .orElseThrow()
                .get("value");
    }

    private static void refuse(int statut, Runnable action) {
        ResponseStatusException erreur = assertThrows(ResponseStatusException.class, action::run);
        assertEquals(statut, erreur.getStatusCode().value());
    }

    // --- Tableau de bord ---

    @Test
    void leTableauDeBordCalculeTousLesIndicateurs() {
        odoo.repondre("sale.order", "read_group",
                List.of(ligne("amount_total", 900.0, "__count", 2), ligne("amount_total", 300.0, "__count", 2)),
                List.of(ligne("amount_total", 1000.0, "__count", 5)),
                List.of(ligne("date_order:month", "novembre", "amount_total", 1000.0),
                        ligne("date_order:month", "decembre", "amount_total", 1200.0)));
        odoo.repondre("res.partner", "search_count", 3);
        odoo.repondre("crm.lead", "search_count", 8, 2);
        odoo.repondre("crm.lead", "read_group",
                List.of(ligne("expected_revenue", 5000.0), ligne("expected_revenue", 2500.0)));

        ReportResponse rapport = service.dashboard("month", null, null);

        assertEquals(1200.0, indicateur(rapport, "Ventes de la periode"));
        assertEquals(4, indicateur(rapport, "Nb de commandes"));
        assertEquals(300.0, indicateur(rapport, "Panier moyen"));
        assertEquals(3, indicateur(rapport, "Nouveaux clients"));
        assertEquals(8, indicateur(rapport, "Opportunites ouvertes"));
        assertEquals(7500.0, indicateur(rapport, "Montant du pipeline"));
        assertEquals(25.0, indicateur(rapport, "Taux de conversion CRM (%)"));
        assertEquals(20.0, indicateur(rapport, "Variation CA vs periode precedente (%)"));
        assertEquals(List.of("novembre", "decembre"), rapport.chart().labels());
    }

    @Test
    void leTableauDeBordResteUtilisableSansDonnees() {
        ReportResponse rapport = service.dashboard("week", null, null);

        assertEquals(0.0, indicateur(rapport, "Panier moyen"));
        assertEquals(0.0, indicateur(rapport, "Taux de conversion CRM (%)"));
        assertEquals(0.0, indicateur(rapport, "Variation CA vs periode precedente (%)"));
        assertNull(rapport.chart());
    }

    @Test
    void unCommercialNonLieAOdooNeVoitAucuneDonnee() {
        utilisateur = new CurrentUser(2L, Role.COMMERCIAL, null);

        ReportResponse rapport = service.dashboard("year", null, null);

        assertTrue(rapport.title().contains("Compte Odoo non lie"));
        assertEquals(0, indicateur(rapport, "Nouveaux clients"));
        assertTrue(odoo.appels.isEmpty());
    }

    // --- Ventes ---

    @Test
    void leRapportDeVentesRespecteLesDatesDemandees() {
        odoo.repondre("sale.order", "read_group",
                List.of(ligne("date_order", "S1", "amount_total", 100.0, "__count", 1), ligne("amount_total", 50)));

        ReportResponse rapport = service.salesReport("week", "2026-01-01", "2026-01-31");

        assertEquals("Rapport de ventes - 2026-01-01 -> 2026-01-31", rapport.title());
        assertEquals("S1", rapport.rows().get(0).get("period"));
        assertEquals("", rapport.rows().get(1).get("period"));
        Map<String, Object> corps = odoo.appels.get(0).corps();
        assertEquals(List.of("date_order:week"), corps.get("groupby"));
        assertTrue(((List<?>) corps.get("domain")).contains(List.of("date_order", "<=", "2026-01-31 23:59:59")));
    }

    @Test
    void uneDateDeDebutApresLaFinEstRefusee() {
        refuse(400, () -> service.salesReport(null, "2026-02-01", "2026-01-01"));
    }

    @Test
    void lesProduitsSontClassesParMontantPuisLimites() {
        odoo.repondre("sale.order.line", "read_group", List.of(
                ligne("product_id", List.of(1, "Chaise"), "product_uom_qty", 10, "price_subtotal", 100.0),
                ligne("product_id", List.of(2, "Bureau"), "product_uom_qty", 2, "price_subtotal", 900.0),
                ligne("product_id", false, "product_uom_qty", 1, "price_subtotal", 5.0)));

        ReportResponse rapport = service.topProducts(2, null, null);

        assertEquals(2, rapport.rows().size());
        assertEquals("Bureau", rapport.rows().get(0).get("product"));
        assertEquals(2L, rapport.rows().get(0).get("id"));
        assertEquals(List.of("Bureau", "Chaise"), rapport.chart().labels());
    }

    @Test
    void lesMeilleursClientsSontClassesParMontant() {
        odoo.repondre("sale.order", "read_group", List.of(
                ligne("partner_id", List.of(5, "Alpha"), "amount_total", 10.0, "__count", 1),
                ligne("partner_id", List.of(6, "Beta"), "amount_total", 80.0, "__count", 3)));

        ReportResponse rapport = service.topCustomers(10, null, null);

        assertEquals("Beta", rapport.rows().get(0).get("customer"));
        assertEquals(3, rapport.rows().get(0).get("order_count"));
    }

    @Test
    void lesVentesSansVendeurOuSansEquipeSontIdentifiees() {
        odoo.repondre("sale.order", "read_group", List.of(
                ligne("user_id", false, "team_id", false, "amount_total", 10.0, "__count", 1),
                ligne("user_id", List.of(7, "Marc"), "team_id", List.of(1, "Rabat"), "amount_total", 90.0, "__count", 2)));

        ReportResponse vendeurs = service.topSellers(5, null, null);
        ReportResponse equipes = service.salesByTeam(1, null, null);

        assertEquals("Marc", vendeurs.rows().get(0).get("seller"));
        assertEquals("Non affecte", vendeurs.rows().get(1).get("seller"));
        assertEquals(1, equipes.rows().size());
        assertEquals("Rabat", equipes.rows().get(0).get("team"));
    }

    @Test
    void sansVenteIlNYAPasDeGraphique() {
        assertNull(service.topProducts(5, null, null).chart());
        assertNull(service.salesReport(null, null, null).chart());
    }

    @Test
    void lesCommandesSontListees() {
        odoo.repondre("sale.order", "search_read", List.of(ligne("id", 42, "name", "S00042",
                "date_order", "2026-01-05 10:00:00", "partner_id", List.of(5, "Alpha"),
                "amount_total", 120.5, "state", "sale")));

        Map<String, Object> commande = service.salesOrders(5, null, null).rows().get(0);

        assertEquals(42L, commande.get("id"));
        assertEquals("Alpha", commande.get("customer"));
        assertEquals("sale", commande.get("state"));
    }

    @Test
    void leDetailDUneCommandeAfficheSesLignes() {
        odoo.repondre("sale.order", "search_read", List.of(ligne("name", "S00042")));
        odoo.repondre("sale.order.line", "search_read", List.of(ligne("product_id", List.of(2, "Bureau"),
                "name", "Bureau noir", "product_uom_qty", 2, "price_unit", 50.0, "discount", 10.0,
                "price_subtotal", 90.0)));

        ReportResponse rapport = service.orderLines(42);

        assertEquals("Commande S00042 - lignes", rapport.title());
        assertEquals(90.0, rapport.rows().get(0).get("subtotal"));
        assertEquals(10.0, rapport.rows().get(0).get("discount"));
    }

    @Test
    void lesCommandesDUnClientPortentSonNom() {
        odoo.repondre("res.partner", "search_read", List.of(ligne("name", "Alpha")));
        odoo.repondre("sale.order", "search_read", List.of(ligne("id", 1, "name", "S1", "amount_total", 5.0)));

        ReportResponse rapport = service.customerOrders(5, 10);

        assertEquals("Commandes - Alpha", rapport.title());
        assertEquals("", rapport.rows().get(0).get("state"));
    }

    @Test
    void unClientInconnuEstDesigneParSonNumero() {
        assertEquals("Commandes - #5", service.customerOrders(5, 10).title());
    }

    @Test
    void unCommercialNeVoitPasLesClientsDesAutres() {
        utilisateur = new CurrentUser(2L, Role.COMMERCIAL, 17L);

        refuse(404, () -> service.customerOrders(5, 10));

        Map<String, Object> corps = odoo.appels.get(1).corps();
        assertTrue(((List<?>) corps.get("domain")).contains(List.of("user_id", "=", 17L)));
    }

    // --- Produits et stock ---

    @Test
    void leStockDUnProduitEstTotalise() {
        odoo.repondre("product.product", "search_read", List.of(ligne("name", "Bureau", "default_code", "B-01")));
        odoo.repondre("stock.quant", "search_read", List.of(
                ligne("location_id", List.of(8, "Rabat"), "quantity", 4.0, "available_quantity", 3.0),
                ligne("location_id", List.of(9, "Casa"), "quantity", 6.5, "available_quantity", 6.5)));

        ReportResponse rapport = service.productStock(2);

        assertEquals("Stock - [B-01] Bureau (total 10.5)", rapport.title());
        assertEquals(2, rapport.rows().size());
    }

    @Test
    void unProduitSansReferenceOuInconnuResteLisible() {
        odoo.repondre("product.product", "search_read",
                List.of(ligne("name", "Bureau", "default_code", false)), List.of());

        assertEquals("Stock - Bureau (total 0.0)", service.productStock(2).title());
        assertEquals("Stock - #2 (total 0.0)", service.productStock(2).title());
    }

    @Test
    void leStockFaibleEstTrieEtLimite() {
        odoo.repondre("product.product", "search_read", List.of(
                ligne("id", 1, "name", "Chaise", "qty_available", 4.0),
                ligne("id", 2, "name", "Bureau", "qty_available", 0.0, "list_price", 99.0),
                ligne("id", 3, "name", "Lampe", "qty_available", 2.0)));

        ReportResponse rapport = service.lowStock(2, 5);

        assertEquals(2, rapport.rows().size());
        assertEquals("Bureau", rapport.rows().get(0).get("name"));
        assertEquals("Lampe", rapport.rows().get(1).get("name"));
    }

    @Test
    void unSeuilDeStockNegatifEstRefuse() {
        refuse(400, () -> service.lowStock(5, -1));
    }

    @Test
    void laRechercheDeProduitsUtiliseLeNomEtLaReference() {
        odoo.repondre("product.product", "search_read",
                List.of(ligne("id", 2, "default_code", "B-01", "name", "Bureau", "list_price", 99.0)));

        ReportResponse rapport = service.productsSearch("bur", 5);

        assertEquals("B-01", rapport.rows().get(0).get("default_code"));
        assertEquals("|", ((List<?>) odoo.appels.get(0).corps().get("domain")).get(0));
        refuse(400, () -> service.productsSearch(null, 5));
    }

    // --- CRM ---

    @Test
    void lePipelineEstTrieParMontant() {
        odoo.repondre("crm.lead", "read_group", List.of(
                ligne("stage_id", List.of(1, "Nouveau"), "expected_revenue", 100.0, "__count", 4),
                ligne("stage_id", List.of(2, "Gagne"), "expected_revenue", 700.0, "__count", 1)));

        ReportResponse rapport = service.crmPipeline();

        assertEquals(List.of("Gagne", "Nouveau"), rapport.chart().labels());
        assertEquals("pie", rapport.chart().type());
        odoo.repondre("crm.lead", "read_group", List.of());
        assertNull(service.crmPipeline().chart());
    }

    @Test
    void lesOpportunitesSontFiltreesParEtapeEtVendeur() {
        odoo.repondre("crm.lead", "search_read", List.of(ligne("id", 9, "name", "Projet",
                "stage_id", List.of(1, "Nouveau"), "partner_id", "Alpha", "user_id", List.of(7, "Marc"),
                "expected_revenue", 100.0, "probability", 20.0)));

        ReportResponse rapport = service.crmOpportunities(1L, 7L, 5);

        assertEquals("Alpha", rapport.rows().get(0).get("partner"));
        List<?> domaine = (List<?>) odoo.appels.get(0).corps().get("domain");
        assertTrue(domaine.contains(List.of("stage_id", "=", 1L)));
        assertTrue(domaine.contains(List.of("user_id", "=", 7L)));
        assertEquals(1, service.crmOpportunities(null, null, 5).rows().size());
    }

    @Test
    void lesEtapesEtLesCommerciauxSontListes() {
        odoo.repondre("crm.stage", "search_read", List.of(ligne("id", 1, "name", "Nouveau")));
        odoo.repondre("res.users", "search_read", List.of(ligne("id", 7, "name", "Marc")));

        assertEquals("Nouveau", service.crmStages().rows().get(0).get("name"));
        assertEquals(7L, service.crmUsers().rows().get(0).get("id"));
    }

    @Test
    void leDetailDUneOpportuniteEstLisible() {
        odoo.repondre("crm.lead", "search_read", List.of(ligne("name", "Projet",
                "stage_id", List.of(1, "Nouveau"), "partner_id", false, "expected_revenue", 100.0,
                "type", "opportunity")));

        ReportResponse rapport = service.crmOpportunity(9);

        assertEquals("Opportunite - Projet", rapport.title());
        assertEquals("Nouveau", rapport.rows().get(1).get("value"));
        assertEquals("Non", rapport.rows().get(2).get("value"));
        assertEquals("", rapport.rows().get(3).get("value"));
    }

    @Test
    void uneOpportuniteIntrouvableRenvoie404() {
        refuse(404, () -> service.crmOpportunity(9));
    }

    @Test
    void uneOpportuniteSansDateUtiliseLeSeuilDemande() {
        odoo.repondre("crm.lead", "search_read", List.of(
                ligne("id", 1, "name", "Sans date", "date_last_stage_update", false),
                ligne("id", 2, "name", "Date illisible", "date_last_stage_update", "hier")));

        ReportResponse rapport = service.dormantOpportunities(30, 5);

        assertEquals(30L, rapport.rows().get(0).get("days_inactive"));
        assertEquals("", rapport.rows().get(1).get("last_activity"));
    }

    @Test
    void uneLivraisonSansDateNEstPasEnRetard() {
        odoo.repondre("sale.order", "search_read", List.of(ligne("id", 1, "name", "S1")));

        assertEquals(0L, service.lateDeliveries(5).rows().get(0).get("days_late"));
    }

    // --- Clients a risque ---

    @Test
    void leScoreDeRisqueDistingueLesClients() {
        odoo.repondre("sale.order", "read_group",
                List.of(ligne("partner_id", List.of(1, "Perdu"), "amount_total", 900.0, "__count", 1, "date_order", ilYA(300)),
                        ligne("partner_id", List.of(2, "Ralenti"), "amount_total", 500.0, "__count", 3, "date_order", ilYA(100)),
                        ligne("partner_id", List.of(3, "Actif"), "amount_total", 500.0, "__count", 3, "date_order", ilYA(2)),
                        ligne("partner_id", List.of(4, "Sans date"), "__count", 1),
                        ligne("partner_id", false, "__count", 1)),
                List.of(ligne("partner_id", List.of(2, "Ralenti"), "date_order", ilYA(500)),
                        ligne("partner_id", List.of(99, "Inconnu"), "date_order", ilYA(500))),
                List.of(ligne("partner_id", List.of(2, "Ralenti"), "amount_total", 50.0)),
                List.of());

        ReportResponse rapport = service.customersAtRisk(90, 10);

        assertEquals(2, rapport.rows().size());
        Map<String, Object> perdu = rapport.rows().get(0);
        assertEquals("Perdu", perdu.get("client"));
        assertEquals(70.0, perdu.get("score"));
        assertEquals("eleve", perdu.get("level"));
        Map<String, Object> ralenti = rapport.rows().get(1);
        assertEquals(100.0, ralenti.get("trend"));
        assertEquals("faible", ralenti.get("level"));
        assertNotNull(rapport.chart());
    }

    // --- Comparaisons ---

    @Test
    void laComparaisonDesCommandesCompteLesCommandes() {
        odoo.repondre("sale.order", "read_group",
                List.of(ligne("date_order:week", "S1", "amount_total", 100.0, "__count", 3)),
                List.of(ligne("date_order:week", "S0", "amount_total", 100.0, "__count", 6)));

        ReportResponse rapport = service.compare("orders", "quarter", "last_year");

        assertEquals("Comparaison - Commandes (trimestre, annee precedente)", rapport.title());
        assertEquals("baisse", indicateur(rapport, "Tendance"));
        assertEquals("-50.0 %", indicateur(rapport, "Difference (%)"));
    }

    @Test
    void laComparaisonDuPanierMoyenPeutEtreStable() {
        odoo.repondre("sale.order", "read_group",
                List.of(ligne("amount_total", 100.0, "__count", 2), ligne("amount_total", 0.0, "__count", 0)),
                List.of(ligne("amount_total", 150.0, "__count", 3)));

        ReportResponse rapport = service.compare("avg_basket", "year", "previous");

        assertEquals("Comparaison - Panier moyen (annee, periode precedente)", rapport.title());
        assertEquals("stable", indicateur(rapport, "Tendance"));
        assertEquals(List.of(50.0, 0.0), rapport.chart().series().get(1).data());
    }

    @Test
    void laComparaisonDesNouveauxClientsPartDeZero() {
        odoo.repondre("res.partner", "read_group",
                List.of(ligne("create_date:week", "S1", "__count", 4)), List.of());

        ReportResponse rapport = service.compare("new_customers", "quarter", "previous");

        assertEquals("100.0 %", indicateur(rapport, "Difference (%)"));
        assertEquals("hausse", indicateur(rapport, "Tendance"));
    }

    @Test
    void laComparaisonParDefautPorteSurLeChiffreDAffairesDuMois() {
        ReportResponse rapport = service.compare(null, " ", null);

        assertEquals("Comparaison - Chiffre d'affaires (mois, periode precedente)", rapport.title());
        assertNull(rapport.chart());
        assertEquals("stable", indicateur(rapport, "Tendance"));
    }

    @Test
    void unModuleOdooAbsentEstSignale() {
        odoo.sansModele("crm.lead").sansModele("stock.quant");

        assertThrows(OdooModelNotFoundException.class, service::crmPipeline);
        assertThrows(OdooModelNotFoundException.class, () -> service.productStock(1));
    }
}
