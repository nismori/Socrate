const LIBELLES = {
    PENSER: "Pense",
    MANGER_ATTENTE: "Attend pour manger",
    MANGER: "Mange"
};

function element(tag, texte, classe) {
    const el = document.createElement(tag);
    if (texte !== undefined) el.textContent = texte;
    if (classe) el.className = classe;
    return el;
}

function afficherEtats(evenements) {
    const dernier = new Map();
    for (const e of evenements) {
        const actuel = dernier.get(e.philosophe);
        if (!actuel || e.horloge > actuel.horloge) dernier.set(e.philosophe, e);
    }
    const conteneur = document.getElementById("etats");
    conteneur.replaceChildren();
    [...dernier.values()]
        .sort((a, b) => a.philosophe.localeCompare(b.philosophe))
        .forEach(e => {
            const carte = element("div", undefined, "carte " + e.type);
            carte.append(
                element("div", e.philosophe, "nom"),
                element("div", LIBELLES[e.type], "action"),
                element("div", "horloge " + e.horloge, "horloge"));
            conteneur.append(carte);
        });
}

function afficherHistorique(evenements) {
    const corps = document.getElementById("historique");
    corps.replaceChildren();
    for (const e of evenements) {
        const ligne = element("tr");
        const badge = element("td", undefined, "badge");
        badge.append(element("span", LIBELLES[e.type], e.type));
        ligne.append(element("td", e.horloge), element("td", e.philosophe), badge);
        corps.append(ligne);
    }
}

async function rafraichir() {
    const reponse = await fetch("/evenements");
    const evenements = await reponse.json();
    afficherEtats(evenements);
    afficherHistorique(evenements);
}

const source = new EventSource("/evenements/flux");
const statut = document.getElementById("statut");
source.onopen = () => { statut.textContent = "Connecté, mise à jour en direct"; rafraichir(); };
source.onerror = () => { statut.textContent = "Connexion perdue, reconnexion…"; };
source.addEventListener("evenement", rafraichir);
