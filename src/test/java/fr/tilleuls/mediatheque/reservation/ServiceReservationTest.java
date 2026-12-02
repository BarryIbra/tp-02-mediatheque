package fr.tilleuls.mediatheque.reservation;

import fr.tilleuls.mediatheque.emprunt.EmpruntRepository;
import fr.tilleuls.mediatheque.emprunt.EmpruntRepositoryEnMemoire;
import fr.tilleuls.mediatheque.model.Adherent;
import fr.tilleuls.mediatheque.model.Categorie;
import fr.tilleuls.mediatheque.model.Document;
import fr.tilleuls.mediatheque.model.Emprunt;
import fr.tilleuls.mediatheque.model.Reservation;
import fr.tilleuls.mediatheque.model.StatutReservation;
import fr.tilleuls.mediatheque.model.TypeDocument;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceReservationTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");
    private final ReservationRepository reservations = new ReservationRepositoryEnMemoire();
    private final EmpruntRepository emprunts = new EmpruntRepositoryEnMemoire();

    private final Adherent adulte = new Adherent("A-0042", "Mme Dupont", Categorie.ADULTE);
    private final Adherent petit = new Adherent("A-0051", "M. Petit", Categorie.ADULTE);
    private final Adherent leroy = new Adherent("A-0063", "Mme Leroy", Categorie.ADULTE);
    private final Document livre = new Document("L-0001", "Les Misérables", TypeDocument.LIVRE);

    @Test
    void R1_refuse_un_document_disponible_en_rayon() {
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));

        ReservationRefuseeException refus = assertThrows(ReservationRefuseeException.class,
                () -> service.reserver(adulte, livre));

        assertTrue(refus.getMessage().contains("n'est pas emprunté"));
    }

    @Test
    void R1_accepte_un_document_actuellement_emprunte() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));

        Reservation reservation = service.reserver(petit, livre);

        assertEquals(StatutReservation.EN_ATTENTE, reservation.statut());
        assertEquals(LocalDate.of(2026, 11, 10), reservation.dateReservation());
    }

    @Test
    void R2_refuse_une_deuxieme_reservation_en_attente_du_meme_document() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        service.reserver(petit, livre);

        ReservationRefuseeException refus = assertThrows(ReservationRefuseeException.class,
                () -> service.reserver(petit, livre));

        assertTrue(refus.getMessage().contains("déjà réservé"));
    }

    @Test
    void R2_reservation_dun_autre_adherent_nest_pas_une_erreur_pour_ce_document() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        service.reserver(petit, livre);

        Reservation reservation = service.reserver(leroy, livre);

        assertEquals(leroy, reservation.adherent());
    }

    @Test
    void R2_une_reservation_disponible_nest_plus_en_cours() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        Reservation disponible = service.reserver(petit, livre);
        disponible.mettreADisposition(LocalDate.of(2026, 11, 24));

        Reservation nouvelle = service.reserver(petit, livre);

        assertEquals(StatutReservation.EN_ATTENTE, nouvelle.statut());
    }

    @Test
    void R3_adulte_est_limite_a_trois_reservations_en_cours() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        for (int i = 1; i <= 3; i++) {
            Document document = new Document("L-" + i, "Livre " + i, TypeDocument.LIVRE);
            emprunts.enregistrer(new Emprunt(adulte, document,
                    LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
            serviceAu(LocalDate.of(2026, 11, 10)).reserver(petit, document);
        }

        Document nouveau = new Document("L-999", "Nouvel emprunt", TypeDocument.LIVRE);
        emprunts.enregistrer(new Emprunt(adulte, nouveau,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ReservationRefuseeException refus = assertThrows(ReservationRefuseeException.class,
                () -> serviceAu(LocalDate.of(2026, 11, 10)).reserver(petit, nouveau));

        assertTrue(refus.getMessage().contains("3 réservations"));
    }

    @Test
    void R3_enfant_est_limite_a_une_reservation_en_cours() {
        Adherent enfant = new Adherent("E-0007", "Léo", Categorie.ENFANT);
        Document premier = new Document("L-100", "Premier", TypeDocument.LIVRE);
        Document second = new Document("L-101", "Second", TypeDocument.LIVRE);
        emprunts.enregistrer(new Emprunt(adulte, premier, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        emprunts.enregistrer(new Emprunt(adulte, second, LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));

        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        service.reserver(enfant, premier);

        assertThrows(ReservationRefuseeException.class, () -> service.reserver(enfant, second));
    }

    @Test
    void R3_une_reservation_disponible_ne_consomme_plus_le_quota() {
        Document premier = new Document("L-300", "Premier", TypeDocument.LIVRE);
        Document second = new Document("L-301", "Second", TypeDocument.LIVRE);
        emprunts.enregistrer(new Emprunt(adulte, premier,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        emprunts.enregistrer(new Emprunt(adulte, second,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        Reservation disponible = service.reserver(petit, premier);
        disponible.mettreADisposition(LocalDate.of(2026, 11, 24));

        Reservation nouvelle = service.reserver(petit, second);

        assertEquals(StatutReservation.EN_ATTENTE, nouvelle.statut());
    }

    @Test
    void R4_reservations_sont_servies_dans_lordre() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        Reservation premier = service.reserver(petit, livre);
        Reservation second = service.reserver(leroy, livre);

        assertEquals(LocalDate.of(2026, 11, 10), premier.dateReservation());
        assertEquals(LocalDate.of(2026, 11, 10), second.dateReservation());
        assertEquals(petit, reservations.duDocument(livre.code()).get(0).adherent());
    }

    @Test
    void R5_et_R6_document_rendu_met_la_plus_ancienne_reservation_disponible() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation reserveLe10 = serviceAu(LocalDate.of(2026, 11, 10));
        reserveLe10.reserver(petit, livre);
        ServiceReservation reserveLe12 = serviceAu(LocalDate.of(2026, 11, 12));
        reserveLe12.reserver(leroy, livre);

        ServiceReservation retourLe19 = serviceAu(LocalDate.of(2026, 11, 19));
        Optional<Reservation> miseDeCote = retourLe19.documentRendu(livre);

        assertTrue(miseDeCote.isPresent());
        assertEquals(petit, miseDeCote.get().adherent());
        assertEquals(StatutReservation.DISPONIBLE, miseDeCote.get().statut());
        assertEquals(LocalDate.of(2026, 11, 24), miseDeCote.get().dateLimiteRetrait());
    }

    @Test
    void R7_document_rendu_sans_reservation_ne_fait_rien() {
        Optional<Reservation> resultat = serviceAu(LocalDate.of(2026, 11, 19)).documentRendu(livre);

        assertTrue(resultat.isEmpty());
    }

    @Test
    void R8_reservation_reste_valable_la_date_limite_incluse() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        Reservation reservation = service.reserver(petit, livre);
        reservation.mettreADisposition(LocalDate.of(2026, 11, 24));

        assertTrue(serviceAu(LocalDate.of(2026, 11, 24)).expirerReservations().isEmpty());
        assertEquals(StatutReservation.DISPONIBLE, reservation.statut());
    }

    @Test
    void R9_exemple_complet_expiration_et_reservation_suivante() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation reserveLe10 = serviceAu(LocalDate.of(2026, 11, 10));
        Reservation petitReservation = reserveLe10.reserver(petit, livre);
        ServiceReservation reserveLe12 = serviceAu(LocalDate.of(2026, 11, 12));
        Reservation leroyReservation = reserveLe12.reserver(leroy, livre);

        ServiceReservation retourLe19 = serviceAu(LocalDate.of(2026, 11, 19));
        retourLe19.documentRendu(livre);
        assertEquals(LocalDate.of(2026, 11, 24), petitReservation.dateLimiteRetrait());

        ServiceReservation le25 = serviceAu(LocalDate.of(2026, 11, 25));
        assertEquals(1, le25.expirerReservations().size());
        assertEquals(StatutReservation.EXPIREE, petitReservation.statut());
        assertEquals(StatutReservation.DISPONIBLE, leroyReservation.statut());
        assertEquals(LocalDate.of(2026, 11, 28), leroyReservation.dateLimiteRetrait());
    }

    @Test
    void les_reservations_dautres_documents_ne_comptent_pas_au_quota() {
        Adherent enfant = new Adherent("E-0007", "Léo", Categorie.ADULTE);
        Document autreDocument = new Document("L-200", "Autre", TypeDocument.LIVRE);
        emprunts.enregistrer(new Emprunt(adulte, autreDocument,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));

        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        service.reserver(enfant, autreDocument);

        assertEquals(1, reservations.deLAdherent(enfant.numero()).size());
    }

    @Test
    void le_depot_filtre_bien_les_adherents_et_les_documents() {
        emprunts.enregistrer(new Emprunt(adulte, livre,
                LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 22)));
        ServiceReservation service = serviceAu(LocalDate.of(2026, 11, 10));
        service.reserver(petit, livre);

        assertEquals(1, reservations.deLAdherent(petit.numero()).size());
        assertTrue(reservations.deLAdherent(leroy.numero()).isEmpty());
        assertEquals(1, reservations.duDocument(livre.code()).size());
        assertTrue(reservations.duDocument("DOC-INEXISTANT").isEmpty());
    }

    private ServiceReservation serviceAu(LocalDate jour) {
        return new ServiceReservation(reservations, emprunts, horlogeAu(jour));
    }

    private static Clock horlogeAu(LocalDate jour) {
        return Clock.fixed(jour.atStartOfDay(PARIS).toInstant(), PARIS);
    }
}
