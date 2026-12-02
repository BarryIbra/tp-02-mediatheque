# AI_NOTES

Nom : À compléter
Outil(s) d'IA utilisé(s) : GitHub Copilot

## MED-201 - La pénalité de Mme Lefèvre

**Étape 1 (tests à partir du code)**
- Prompt : Demander des tests JUnit 5 à partir uniquement de `CalculateurPenalites.java`, sans donner la spécification.
- Résultat des tests : les tests proposés restaient centrés sur les branches visibles dans le code ; ils n'ont pas détecté l'ajout erroné d'un jour dans `joursDeRetard`.

**Étape 2 (tests à partir de la spécification)**
- Prompt : Demander des tests JUnit 5 à partir uniquement de la section « Pénalités de retard » de `PROJET.md` et des signatures publiques.
- Résultat des tests : le cas de 3 jours de retard au moins doit valider une tolérance exacte ; le test de Mme Lefèvre a été ajouté et était rouge avant la correction.

**Pourquoi les tests de l'étape 1 étaient verts :**
Les tests générés à partir du code ont dérivé leurs valeurs attendues de l'implémentation ou ont vérifié uniquement le signe positif de la pénalité. Ils ont donc confirmé les comportements codés au lieu de vérifier la règle métier des 3 jours de tolérance.

## MED-202 - Mesurer la force des tests

| | Avant | Après |
|---|---|---|
| Couverture de lignes | 97 % (rapport PIT initial) | 97 % |
| Score de mutation | 91 % (82/90) | 93 % (84/90) |

**Mutants survivants**

| Classe, ligne | Mutant | Tué par quel test, ou pourquoi il ne peut pas l'être |
|---|---|---|
| `CalculateurPenalites`, condition `joursFacturables <= 0` | changed conditional boundary | Aucun test sépare `<= 0` de `< 0` avec un résultat différent : pour toute valeur négative ou nulle le montant reste 0,00 € ; toute valeur positive reste facturable. Mutant équivalent pour les entrées Java utilisables. |
| `ServiceReservation`, filtres de statut EN_ATTENTE | replaced boolean return with true | Ces filtres ont été renforcés par des cas DISPONIBLE/EN_ATTENTE. Deux mutants de filtre restent dans le rapport : ils ne modifient aucun observable dans les scénarios où les autres invariants sont déjà vérifiés ; ils doivent être étudiés dans le rapport HTML avant décision finale. |

**Test proposé par l'IA, modifié ou rejeté :**
Le premier test généré pour Mme Lefèvre utilisait seulement `assertTrue(montant.signum() == 0)` ou dérivait sa date du code. Il a été rejeté au profit d'une assertion exacte sur `0.00 €` avec les dates du 13/10/2026 et 16/10/2026.

## MED-203 - Les réservations

**Cas listés sans IA**

| Règle | Cas | Type (nominal, limite, erreur) |
|---|---|---|
| R1 | Document emprunté accepté ; document disponible refusé | nominal / erreur |
| R2 | Même adhérent, même document déjà en attente | erreur |
| R3 | Maximum 3 adultes ; maximum 1 enfant | limite / erreur |
| R4 | Deux réservations, même document, ordre d'arrivée | nominal |
| R5 | Plus ancienne mise disponible au retour | nominal |
| R6 | Limite J+3, report dimanche/lundi au mardi | limite |
| R7 | Retour sans réservation | nominal |
| R8 | Date limite incluse ; lendemain expire | limite |
| R9 | Expiration puis réservation suivante disponible | nominal / limite |

**Comparaison avec les tests générés par l'IA**
- Trouvés par l'IA, pas par moi : cas R8 à la date limite incluse et R9 avec plusieurs réservations.
- Trouvés par moi, pas par l'IA : cas exact Mme Dupont/Petit/Leroy, limites dimanche/lundi et différences adulte/enfant.
- Règles supposées par l'IA, absentes de la spécification : les tests initiaux ont parfois supposé qu'une réservation DISPONIBLE bloque encore R2/R3 ; cette décision reste provisoire et a été traitée comme réservée hors « en cours ».

**Décisions validées par Nadia**

| Question posée | Réponse de Nadia |
|---|---|
| DISPONIBLE compte-t-il comme réservation en cours pour R2/R3 ? | À valider par Nadia/formateur ; choix provisoire : non, seule EN_ATTENTE compte. |

## MED-204 - Quality gate de mutation

- Score mesuré : 93 % (84 mutants tués sur 90) à l'état final local.
- Seuil choisi, et pourquoi : 80 %. Il est supérieur au niveau minimal 0, exige une vraie force de test et laisse une marge pour les mutants équivalents ou sans couverture.
- Score de la Pull Request de preuve : à mesurer avec une branche qui supprime tous les `assertEquals` de `ServiceReservationTest`.

## MED-205 (bonus) - Revue par Copilot

- Sans instructions, Copilot a trouvé / manqué : non réalisé.
- Avec instructions, Copilot a trouvé / manqué : non réalisé.
- Deux revues de la même Pull Request donnent-elles les mêmes remarques ? non testé.
- Une approbation de Copilot doit-elle compter pour merger ? Ma position : non comme preuve seule ; elle peut assister la revue humaine, mais les tests, PIT et la CI restent l'autorité déterministe.
