package ma.emsi.odooassistant.service.impl;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import ma.emsi.odooassistant.odoo.OdooJson2Client;

/** Remplace Odoo dans les tests : renvoie des reponses preparees et garde la trace des appels. */
class FauxOdoo extends OdooJson2Client {

    record Appel(String modele, String methode, Map<String, Object> corps) {
    }

    private final Map<String, Deque<Object>> reponses = new HashMap<>();
    private final Set<String> modelesAbsents = new HashSet<>();
    final List<Appel> appels = new ArrayList<>();

    FauxOdoo() {
        super(null, "test", "test");
    }

    /** Les reponses sont donnees dans l'ordre ; la derniere est ensuite repetee. */
    FauxOdoo repondre(String modele, String methode, Object... valeurs) {
        reponses.put(modele + "/" + methode, new ArrayDeque<>(Arrays.asList(valeurs)));
        return this;
    }

    FauxOdoo sansModele(String modele) {
        modelesAbsents.add(modele);
        return this;
    }

    @Override
    public Object call(String modele, String methode, Map<String, Object> corps) {
        appels.add(new Appel(modele, methode, corps));
        Deque<Object> file = reponses.get(modele + "/" + methode);
        if (file == null) {
            return "search_count".equals(methode) ? (Object) 0 : List.of();
        }
        return file.size() > 1 ? file.poll() : file.peek();
    }

    @Override
    public boolean modelExists(String modele) {
        return !modelesAbsents.contains(modele);
    }
}
