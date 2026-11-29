package app.spark.data

import android.content.Context
import app.spark.core.Prompt
import app.spark.core.Reel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

/**
 * Answers a question the user asks about a reel, by putting it to a Gemini model with their
 * own key, along with the reel and what they asked about it before. The answer is kept
 * with the reel ([Store.asked]).
 */
object Asker {

    sealed interface Reply {
        data class Answer(val text: String) : Reply

        /** [said] is the service's own explanation, when it gave one. */
        data class Failed(val why: Writer.Why, val said: String? = null) : Reply
    }

    /** Asks [question] about [reel]. Call from the main thread; the waiting is done off it. */
    suspend fun ask(context: Context, reel: Reel, question: String): Reply {
        val key = Writer.key.value ?: return Reply.Failed(Writer.Why.KEY)
        val earlier = Store.kept.value.asked[reel.id].orEmpty().map { it.question to it.answer }
        val reply = try {
            withContext(Dispatchers.IO) {
                var last: Gemini.Refused? = null
                var answer: String? = null
                // The first model that answers is the one that is heard.
                for (model in Gemini.models(key)) {
                    try {
                        answer = Gemini.ask(key, model, Prompt.ANSWERER, Prompt.followUp(reel, question, earlier))
                        break
                    } catch (e: Gemini.Refused) {
                        if (e.why == Gemini.Why.KEY) throw e
                        last = e
                    }
                }
                answer?.let { Reply.Answer(it.trim()) } ?: throw last ?: Gemini.Refused(Gemini.Why.OTHER, "No model to ask.")
            }
        } catch (e: Gemini.Refused) {
            when (e.why) {
                Gemini.Why.KEY -> Reply.Failed(Writer.Why.KEY, e.said)
                Gemini.Why.QUOTA -> Reply.Failed(Writer.Why.QUOTA, e.said)
                else -> Reply.Failed(Writer.Why.OTHER, e.said)
            }
        } catch (_: IOException) {
            Reply.Failed(Writer.Why.OFFLINE)
        }
        if (reply is Reply.Answer) Store.asked(reel, question, reply.text)
        return reply
    }
}
