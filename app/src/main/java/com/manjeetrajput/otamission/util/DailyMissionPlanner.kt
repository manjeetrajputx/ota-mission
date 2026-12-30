package com.manjeetrajput.otamission.util

import com.manjeetrajput.otamission.data.entity.TimetableSessionEntity
import com.manjeetrajput.otamission.data.model.SessionType
import java.time.DayOfWeek
import java.time.LocalDate

data class AssignedMission(
    val dateKey: String,
    val sessionId: Long,
    val displayTitle: String,
    val assignedSubject: String,
    val assignedTopic: String,
    val taskTarget: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val durationMinutes: Int,
    val sessionType: SessionType,
    val isSundayMock: Boolean = false
)

data class SundayMockSlot(
    val mockCode: String,
    val title: String,
    val subject: String,
    val topic: String,
    val taskTarget: String,
    val startMinutes: Int,
    val endMinutes: Int,
    val sessionType: SessionType
)

/**
 * Pure Kotlin deterministic offline planner for CDS OTA preparation.
 * Automatically rotates GK subjects across the week, assigns English Grammar topics,
 * CDS PYQ practice sets, and Sunday Mock Test schedule without requiring internet.
 */
object DailyMissionPlanner {

    private val englishGrammarTopics = listOf(
        "Spotting Errors — Subject-Verb Agreement" to "Target: 25 Spotting Errors Qs + revise 5 core concord rules",
        "Tenses & Conditional Sentences" to "Target: 20 Sentence Improvement Qs + sequence of tenses notes",
        "Prepositions & Fixed Prepositions" to "Target: 30 Fill-in-the-blank Qs + list 15 high-frequency pairs",
        "Pronouns, Articles & Determiners" to "Target: 25 Error Detection Qs + review article exceptions",
        "Active/Passive Voice & Direct/Indirect" to "Target: 20 Transformation Qs + check tense-shift table",
        "Conjunctions, Clauses & Parallelism" to "Target: 20 Clause & Ordering Qs (S1–S6 / PQRS)",
        "Vocabulary — Synonyms, Antonyms & Idioms" to "Target: 30 Vocab Qs + 15 roots/idioms flashcards"
    )

    private val englishLectureTopics = listOf(
        "Parts of Speech & Error Spotting Framework" to "Complete 1 lecture + extract 10 exam-style examples",
        "Ordering of Words & Sentences (PQRS)" to "Complete 1 lecture + solve 15 jumble sets with timer",
        "Cloze Test & Reading Comprehension" to "Complete 1 lecture + practice 2 passages (90%+ accuracy)",
        "Idiom, Phrase & Prepositional Verb Usage" to "Complete 1 lecture + make 1-page quick revision sheet",
        "Sentence Completion & Word Meaning" to "Complete 1 lecture + solve 20 contextual usage Qs",
        "Mixed CDS English Marathon Drill" to "Complete 1 lecture + review top 20 recurring mistakes"
    )

    private val historyAncientTopics = listOf(
        "Indus Valley, Vedic Age & Buddhism/Jainism" to "Read core notes + solve 25 CDS History MCQs",
        "Mauryan, Gupta & Sangam Dynasties" to "Read core notes + revise inscriptions & administration",
        "Delhi Sultanate & Mughal Administration" to "Read core notes + solve 20 medieval India MCQs",
        "Bhakti & Sufi Movements + Art & Culture" to "Revise saints, architecture & 20 static culture Qs"
    )

    private val historyModernTopics = listOf(
        "Revolt of 1857 & Socio-Religious Reforms" to "Read timeline + solve 25 Modern History Qs",
        "Indian National Congress (1885–1918)" to "Revise sessions, presidents & moderates vs extremists",
        "Gandhian Era (1919–1942) & Mass Movements" to "Read chronology + solve 30 CDS Modern History Qs",
        "Constitutional Acts (1773–1947) & Governor-Generals" to "Make act comparison table + solve 25 PYQs"
    )

    private val geographyTopics = listOf(
        "Indian Physiography, Passes & Himalayas" to "Map drill + solve 25 Geography MCQs",
        "Indian Drainage System & River Projects" to "Trace tributaries + solve 25 river-based Qs",
        "Indian Monsoon, Climate & Natural Vegetation" to "Revise Koeppen types & winds + 20 MCQs",
        "World Physical — Atmosphere, Currents & Winds" to "Revise ocean currents & local winds + 25 MCQs",
        "Soils, Agriculture & Mineral Resources" to "Revise crop/soil table + solve 20 CDS Geo Qs"
    )

    private val polityTopics = listOf(
        "Preamble, Citizenship & Fundamental Rights" to "Revise Articles 12–35 + solve 25 Polity Qs",
        "DPSP, Fundamental Duties & Amendments" to "Revise 42nd/44th/86th/101st–106th + 20 MCQs",
        "Parliament, President & Council of Ministers" to "Revise money bills & veto powers + 25 Polity Qs",
        "Supreme Court, High Courts & Writs" to "Revise Articles 32/226 & jurisdiction + 20 MCQs",
        "Constitutional & Non-Constitutional Bodies" to "Revise ECI, CAG, UPSC, Finance Comm. + 25 Qs"
    )

    private val scienceTopics = listOf(
        "Physics — Optics, Electricity & Magnetism" to "Revise formulas/lenses + solve 25 Science Qs",
        "Physics — Motion, Sound, Work & Gravitation" to "Revise laws & units + solve 25 CDS Physics Qs",
        "Chemistry — Acids, Bases, Salts & Periodic Table" to "Revise pH/alloys/isotopes + solve 25 Chem Qs",
        "Biology — Human Body Systems & Vitamins" to "Revise organs, hormones & diseases + 25 Bio Qs",
        "Biology — Cell, Genetics & Plant Physiology" to "Revise NCERT Class 9–10 tables + 25 Bio Qs"
    )

    private val staticDefenceTopics = listOf(
        "Indian Defence — Commands, Ranks & Missiles" to "Revise Army/Navy/IAF commands + 25 Defence Qs",
        "Economy — RBI, Monetary Policy & Budgets" to "Revise inflation, Repo/CRR & Five-Year Plans + 20 Qs",
        "Environment, National Parks & Ramsar Sites" to "Map revision + solve 20 Ecology & Bio-diversity Qs",
        "Static GK — Books, Awards & Intl. Orgs" to "Revise HQ/treaties + solve 25 Static GK Qs"
    )

    private val currentAffairsThemes = listOf(
        "Defence Exercises, Appointments & Operations" to "Read daily notes + log 10 Defence CA one-liners",
        "National Policies, Schemes & Summits" to "Summarize key govt schemes + solve 15 CA MCQs",
        "International Relations & Geopolitics" to "Track global summits/treaties + 15 CA MCQs",
        "Science, Space (ISRO) & Tech Updates" to "Revise missions & awards + solve 15 CA MCQs",
        "Sports, Awards & Important Days" to "Compile weekly CA table + solve 20 rapid-fire Qs",
        "Weekly Current Affairs Consolidated Revision" to "Revise Mon–Fri CA notes + solve 25 weekly quiz Qs"
    )

    private val pyqSets = listOf(
        "CDS English PYQ — Spotting Errors & Ordering" to "Target: Solve 30 PYQs (2021–2024) & log wrong rules",
        "CDS GK PYQ — History & Indian Polity" to "Target: Solve 30 PYQs (2020–2024) with elimination",
        "CDS English PYQ — Vocab, Idioms & Cloze" to "Target: Solve 30 PYQs (2020–2024) + revise meanings",
        "CDS GK PYQ — Geography & Environment" to "Target: Solve 30 PYQs (2021–2024) + map verification",
        "CDS GK PYQ — General Science (NCERT)" to "Target: Solve 30 PYQs (2020–2024) + formula recap",
        "CDS Mixed PYQ Timed Drill (English + GK)" to "Target: 40 Qs in 35 min + analyse accuracy %"
    )

    /**
     * Weekly GK rotation map (Mon–Sat). Sunday is dedicated to Full Mock Test.
     */
    fun gkSubjectForDay(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "History (Ancient & Medieval)"
        DayOfWeek.TUESDAY -> "Geography"
        DayOfWeek.WEDNESDAY -> "Indian Polity"
        DayOfWeek.THURSDAY -> "General Science"
        DayOfWeek.FRIDAY -> "History (Modern India)"
        DayOfWeek.SATURDAY -> "Economy, Defence & Static GK"
        DayOfWeek.SUNDAY -> "CDS OTA Full Mock Test"
    }

    fun assignMissionFor(
        date: LocalDate,
        session: TimetableSessionEntity,
        autoRotateEnabled: Boolean = true
    ): AssignedMission {
        val dateKey = TimeUtils.dateKeyFor(date)
        val dayIndex = (date.toEpochDay()).toInt().let { ((it % 1000) + 1000) % 1000 }
        val dow = date.dayOfWeek

        if (!autoRotateEnabled) {
            return AssignedMission(
                dateKey = dateKey,
                sessionId = session.id,
                displayTitle = session.title,
                assignedSubject = session.subjectName,
                assignedTopic = session.notes.ifBlank { session.title },
                taskTarget = if (session.sessionType == SessionType.STUDY) {
                    "Complete full ${session.durationMinutes}-minute focused block"
                } else {
                    "Recharge and prepare for next scheduled block"
                },
                startMinutes = session.startMinutes,
                endMinutes = session.endMinutes,
                durationMinutes = session.durationMinutes,
                sessionType = session.sessionType,
                isSundayMock = dow == DayOfWeek.SUNDAY
            )
        }

        val lowerTitle = session.title.lowercase()
        val lowerSubject = session.subjectName.lowercase()

        return when (session.sessionType) {
            SessionType.SHORT_BREAK -> AssignedMission(
                dateKey = dateKey,
                sessionId = session.id,
                displayTitle = session.title,
                assignedSubject = "Short Break",
                assignedTopic = "Hydrate, Stretch & Eye Reset",
                taskTarget = "Step away from screens for ${session.durationMinutes} min. No scrolling.",
                startMinutes = session.startMinutes,
                endMinutes = session.endMinutes,
                durationMinutes = session.durationMinutes,
                sessionType = session.sessionType
            )

            SessionType.LUNCH_NAP -> AssignedMission(
                dateKey = dateKey,
                sessionId = session.id,
                displayTitle = session.title,
                assignedSubject = "Lunch + Nap",
                assignedTopic = "Meal & 20-Min Tactical Power Nap",
                taskTarget = "Eat light, rest deeply, wake sharp before afternoon session.",
                startMinutes = session.startMinutes,
                endMinutes = session.endMinutes,
                durationMinutes = session.durationMinutes,
                sessionType = session.sessionType
            )

            SessionType.STUDY -> {
                when {
                    // English Grammar slot
                    lowerTitle.contains("grammar") || lowerSubject.contains("grammar") -> {
                        val (topic, target) = englishGrammarTopics[dayIndex % englishGrammarTopics.size]
                        AssignedMission(
                            dateKey, session.id, session.title, "English Grammar",
                            topic, target, session.startMinutes, session.endMinutes,
                            session.durationMinutes, session.sessionType
                        )
                    }

                    // English Lecture slot
                    lowerTitle.contains("english") || lowerSubject.contains("english") -> {
                        val (topic, target) = englishLectureTopics[dayIndex % englishLectureTopics.size]
                        AssignedMission(
                            dateKey, session.id, session.title, session.subjectName,
                            topic, target, session.startMinutes, session.endMinutes,
                            session.durationMinutes, session.sessionType
                        )
                    }

                    // GK + Current Affairs slot
                    lowerTitle.contains("current") || lowerSubject.contains("current") -> {
                        val gkSubj = gkSubjectForDay(dow)
                        val (caTopic, caTarget) = currentAffairsThemes[dayIndex % currentAffairsThemes.size]
                        AssignedMission(
                            dateKey, session.id, session.title, "$gkSubj + Current Affairs",
                            caTopic, caTarget, session.startMinutes, session.endMinutes,
                            session.durationMinutes, session.sessionType
                        )
                    }

                    // Core General Knowledge slot (weekly rotation!)
                    lowerTitle.contains("general knowledge") || lowerTitle == "gk" ||
                        lowerSubject.contains("general knowledge") -> {
                        val rotatedSubject = gkSubjectForDay(dow)
                        val (topic, target) = when (dow) {
                            DayOfWeek.MONDAY -> historyAncientTopics[dayIndex % historyAncientTopics.size]
                            DayOfWeek.TUESDAY -> geographyTopics[dayIndex % geographyTopics.size]
                            DayOfWeek.WEDNESDAY -> polityTopics[dayIndex % polityTopics.size]
                            DayOfWeek.THURSDAY -> scienceTopics[dayIndex % scienceTopics.size]
                            DayOfWeek.FRIDAY -> historyModernTopics[dayIndex % historyModernTopics.size]
                            DayOfWeek.SATURDAY -> staticDefenceTopics[dayIndex % staticDefenceTopics.size]
                            DayOfWeek.SUNDAY -> "Full GK Mock Review & Weak Area Recap" to "Target: Analyse 30 weak GK questions"
                        }
                        AssignedMission(
                            dateKey, session.id, "GK: $rotatedSubject", rotatedSubject,
                            topic, target, session.startMinutes, session.endMinutes,
                            session.durationMinutes, session.sessionType
                        )
                    }

                    // PYQ + Revision slot
                    lowerTitle.contains("pyq") || lowerTitle.contains("revision") ||
                        lowerSubject.contains("pyq") || lowerSubject.contains("revision") -> {
                        val (topic, target) = pyqSets[dayIndex % pyqSets.size]
                        AssignedMission(
                            dateKey, session.id, session.title, "CDS PYQ + Revision",
                            topic, target, session.startMinutes, session.endMinutes,
                            session.durationMinutes, session.sessionType
                        )
                    }

                    // Custom user study slot
                    else -> {
                        val fallbackTopic = session.notes.ifBlank { "${session.subjectName} — Focused Study" }
                        AssignedMission(
                            dateKey, session.id, session.title, session.subjectName,
                            fallbackTopic,
                            "Target: Complete ${session.durationMinutes}-min block + 15 practice Qs",
                            session.startMinutes, session.endMinutes,
                            session.durationMinutes, session.sessionType
                        )
                    }
                }
            }
        }
    }

    /**
     * Autonomous Sunday CDS OTA Mock Test Schedule.
     */
    fun sundayMockSlots(date: LocalDate): List<SundayMockSlot> {
        val mockNum = ((date.dayOfYear / 7) % 12) + 1
        return listOf(
            SundayMockSlot(
                mockCode = "SUN_ENG_MOCK",
                title = "Sunday Mock #$mockNum — English Paper",
                subject = "CDS OTA English Mock",
                topic = "Full 120-Question English Mock Test (Exam Mode)",
                taskTarget = "Target: 120 Qs in 120 min • Aim 75+ net score • No interruptions",
                startMinutes = 10 * 60 + 30,
                endMinutes = 12 * 60 + 30,
                sessionType = SessionType.STUDY
            ),
            SundayMockSlot(
                mockCode = "SUN_BREAK",
                title = "Sunday Recovery & Lunch",
                subject = "Lunch + Reset",
                topic = "Post-Paper Meal & Mental Reset",
                taskTarget = "Hydrate, eat well, avoid checking Paper 1 answers yet.",
                startMinutes = 12 * 60 + 30,
                endMinutes = 13 * 60 + 30,
                sessionType = SessionType.LUNCH_NAP
            ),
            SundayMockSlot(
                mockCode = "SUN_GK_MOCK",
                title = "Sunday Mock #$mockNum — GK Paper",
                subject = "CDS OTA GK Mock",
                topic = "Full 120-Question General Knowledge Mock Test",
                taskTarget = "Target: 120 Qs in 120 min • Strict negative marking discipline",
                startMinutes = 13 * 60 + 30,
                endMinutes = 15 * 60 + 30,
                sessionType = SessionType.STUDY
            ),
            SundayMockSlot(
                mockCode = "SUN_ANALYSIS",
                title = "Sunday Mock Analysis & Error Log",
                subject = "Mock Analysis & Strategy",
                topic = "Review Unattempted, Wrong & Guessed Questions",
                taskTarget = "Log weak topics for next Mon–Sat rotation • Calculate OTA score",
                startMinutes = 15 * 60 + 30,
                endMinutes = 16 * 60 + 30,
                sessionType = SessionType.STUDY
            )
        )
    }

    fun isAutomationActiveOn(dateKey: String, firstActivationDateKey: String): Boolean {
        if (firstActivationDateKey.isBlank()) return true
        return dateKey >= firstActivationDateKey
    }
}
