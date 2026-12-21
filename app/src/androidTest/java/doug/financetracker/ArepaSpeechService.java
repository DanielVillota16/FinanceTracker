package doug.financetracker;

/** Space-grouped transcription reported by a Spanish speech recognizer. */
public final class ArepaSpeechService extends FixtureSpeechService {
    @Override protected String partial() { return "me gasté 15 000"; }
    @Override protected String transcript() { return "me gasté 15 000 en una arepa"; }
}
