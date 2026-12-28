package org.openeel.lib.xapi.ext

import io.ktor.http.toHttpDate
import io.ktor.util.date.GMTDate
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive
import org.openeel.lib.xapi.model.XAPI_PROGRESSED_EXTENSIONS
import org.openeel.lib.xapi.model.XapiActivity
import org.openeel.lib.xapi.model.XapiActor
import org.openeel.lib.xapi.model.XapiAgent
import org.openeel.lib.xapi.model.XapiContext
import org.openeel.lib.xapi.model.XapiContextActivities
import org.openeel.lib.xapi.model.XapiObjectType
import org.openeel.lib.xapi.model.XapiStatement
import org.openeel.lib.xapi.model.XapiStatementRef
import org.openeel.lib.xapi.model.XapiVerb
import kotlin.time.Instant
import kotlin.uuid.Uuid

/**
 * When an xAPI agent is used in an actor field, objectType is not required. When it is the object
 * of a statement, the objectType is required.
 *
 * XapiGroup and XapiStatementRef always serialize the objectType. If the object is an Activity, then
 * objectType can be omitted.
 */
@Suppress("IntroduceWhenSubject")
fun XapiStatement.addObjectTypeIfRequired(): XapiStatement {
    val stmtObject = `object`

    return when {
        stmtObject is XapiAgent && stmtObject.objectType == null -> this.copy(
            `object` = stmtObject.copy(objectType = XapiObjectType.Agent)
        )
        stmtObject is XapiStatement && stmtObject.objectType == null -> this.copy(
            `object` = stmtObject.copy(objectType = XapiObjectType.Statement)
        )
        else -> this
    }
}


/**
 * Add the assignmentActivityId to the statement as per the Assignment Recipe, if not already present.
 * This is used when a statement is received (from an activity provider e.g. a lesson) to link the
 * statement with the parent. if not already present.
 *
 * @param assignmentActivityId the activity id of the assignment
 * @return the updated statement
 */
fun XapiStatement.asAssignmentRecipeStmt(
    assignmentActivityId: String
): XapiStatement {

    val idInGrouping = context?.contextActivities?.grouping?.any {
        it.id == assignmentActivityId
    } == true

    return if(!idInGrouping) {
        this.copy(
            context = (context ?: XapiContext()).copy(
                contextActivities = (context?.contextActivities ?: XapiContextActivities()).copy(
                    grouping = buildList {
                        context?.contextActivities?.grouping?.also {
                            addAll(it)
                        }
                        add(XapiActivity(id = assignmentActivityId))
                    }
                )
            )
        )
    }else {
        this
    }
}

fun XapiStatement.asAssignmentRecipeStmtIfIdNotNull(
    assignmentActivityId: String?
): XapiStatement {
    return assignmentActivityId?.let {
        this.asAssignmentRecipeStmt(it)
    } ?: this
}

/**
 * Get the last-modified for a list of statements being returned as per
 *
 * https://github.com/adlnet/xAPI-Spec/blob/master/xAPI-Communication.md#213-get-statements
 */
fun List<XapiStatement>.lastModifiedForRetrievedStatements(
    ascendingOrder: Boolean = true,
    consistentThrough: Instant,
): Instant {
    return if(ascendingOrder && isNotEmpty()) {
        last().stored ?: throw IllegalArgumentException("Retrieved statement should have stored set")
    }else if(!ascendingOrder && isNotEmpty()) {
        first().stored ?: throw IllegalArgumentException("Retrieved statement should have stored set")
    }else {
        consistentThrough
    }
}

fun List<XapiStatement>.lastModifiedGMTStringForRetrievedStatements(
    ascendingOrder: Boolean,
    consistentThrough: Instant,
) : String {
    return GMTDate(
        lastModifiedForRetrievedStatements(
            ascendingOrder, consistentThrough
        ).toEpochMilliseconds()
    ).toHttpDate()
}

fun List<XapiStatement>.mostRecentByTimestampOrNull() : XapiStatement? {
    return maxByOrNull { it.timestamp ?: EPOCH }
}

fun List<XapiStatement>.mostRecentByTimestamp(): XapiStatement {
    return mostRecentByTimestampOrNull() ?: throw IllegalArgumentException("No statements in list")
}

fun XapiStatement.contextOrBlank(): XapiContext {
    return context ?: XapiContext()
}

/**
 * Add the activityToAdd to the contextActivities.grouping list if not already found
 */
fun XapiStatement.addActivityToContextActivitiesGrouping(
    activityToAdd: XapiActivity
): XapiStatement {
    return copy(
        context = contextOrBlank().let { ctx ->
            ctx.copy(
                contextActivities = ctx.contextActivitiesOrBlank().let { ctxActivities ->
                    ctxActivities.copy(
                        grouping = (ctxActivities.grouping ?: emptyList()).addOrReplaceById(
                            other = activityToAdd
                        )
                    )
                }
            )
        }
    )
}

fun XapiStatement.addActivitiesToContextActivitiesGrouping(
    activitiesToAdd: List<XapiActivity>
): XapiStatement {
    return activitiesToAdd.fold(this) { stmt, activity ->
        stmt.addActivityToContextActivitiesGrouping(activity)
    }
}


fun XapiStatement.removeActivityFromContextActivitiesGrouping(
    idToRemove: String
) : XapiStatement {
    return copy(
        context = contextOrBlank().let { ctx ->
            ctx.copy(
                contextActivities = ctx.contextActivitiesOrBlank().let { ctxActivities ->
                    ctxActivities.copy(
                        grouping = (ctxActivities.grouping ?: emptyList()).filter {
                            it.id != idToRemove
                        }
                    )
                }
            )
        }
    )
}

fun XapiStatement.objectActivityOrNull(): XapiActivity? {
    return `object` as? XapiActivity
}

fun XapiStatement.objectActivityNameOrNull(): Map<String, String>? {
    return objectActivityOrNull()?.definition?.name
}

fun XapiStatement.objectSubstatementOrNull(): XapiStatement? {
    return `object` as? XapiStatement
}

/**
 * Where the receiver [XapiStatement.`object`] is an [XapiActivity] or [XapiStatementRef]
 * which have a string ID, then return the id, otherwise, null.
 *
 * @receiver any [XapiStatement]
 * @return ID string of [XapiStatement.`object`] is an [XapiActivity] or
 *         [XapiStatementRef], otherwise null
 */
fun XapiStatement.objectIdOrNull(): String? {
    return when(`object`) {
        is XapiActivity -> `object`.id
        is XapiStatementRef -> `object`.id
        else -> null
    }
}

/**
 * Given a list of statements, filter to include only the most recent statement per object id
 * (e.g. per activity id etc).
 */
fun List<XapiStatement>.distinctByMostRecentTimestampForActivityId(): List<XapiStatement> {
    return mapNotNull {
        it.`object`.idAsStringOrNull()?.let { id -> Pair(id, it) }
    }.groupBy {
        it.first
    }.map { entry ->
        entry.value.maxBy { it.second.timestamp ?: EPOCH }.second
    }
}

fun List<XapiStatement>.sortedByTimestampDescending() : List<XapiStatement> {
    return sortedByDescending { it.timestamp ?: EPOCH }
}

/**
 * Returns a copy of the statement with the activity name updated. If the object is not an activity,
 * it has no effect
 */
fun XapiStatement.copyWithObjectActivityName(
    name: Map<String, String>
) : XapiStatement {
    return copy(
        `object` = objectActivityOrNull()?.copyWithDefinitionName(name) ?: this.`object`
    )
}

fun XapiStatement.copyWithObjectActivityDescription(
    description: Map<String, String>
): XapiStatement {
    return copy(
        `object` = objectActivityOrNull()?.copyWithDefinitionDescription(description) ?: this.`object`
    )
}

fun XapiStatement.requireId(): Uuid {
    return id ?: throw IllegalStateException("XapiStatement.requireId: id was null")
}



val XapiStatement.resultProgressExtension: Int?
    get() = result?.extensions?.let { extensions ->
        XAPI_PROGRESSED_EXTENSIONS.firstNotNullOfOrNull { extensionKey ->
            extensions.get(extensionKey)?.jsonPrimitive?.intOrNull
        }
    }


/**
 * Shorthand to determine if this statement contains completion or progress data.
 */
fun XapiStatement.isCompletionOrProgress(): Boolean {
    return result?.completion != null || resultProgressExtension != null
}

/**
 * Get a list of all actors referenced in this statement or its substatement including:
 * The statement actor itself
 * The object if it is an actor
 * Actors from a substatement
 * The team and instructor actor from context
 * The authority actor
 */
fun XapiStatement.allActors(): List<XapiActor> {
    return buildList {
        add(actor)
        (`object` as? XapiActor)?.also { add(it) }
        (`object` as? XapiStatement)?.also {
            addAll(it.allActors())
        }
        context?.team?.also { add(it) }
        context?.instructor?.also { add(it) }
        authority?.also { add(it) }
    }
}

/**
 * Get a list of all the activities with a definition related to the statement (e.g. those that
 * will need to be stored in the database's Activity table).
 */
fun XapiStatement.allDefinedActivities(): List<XapiActivity> {
    return buildList {
        fun addAllDefinedActivitiesInternal(list: List<XapiActivity>?) {
            list?.filter { it.definition != null }?.also { addAll(it) }
        }

        (`object` as? XapiActivity)?.takeIf { it.definition != null }?.also { add(it) }

        (`object` as? XapiStatement)?.also { subStatement ->
            addAll(subStatement.allDefinedActivities())
        }

        addAllDefinedActivitiesInternal(context?.contextActivities?.parent)
        addAllDefinedActivitiesInternal(context?.contextActivities?.grouping)
        addAllDefinedActivitiesInternal(context?.contextActivities?.category)
        addAllDefinedActivitiesInternal(context?.contextActivities?.other)
    }
}

fun XapiStatement.allActivities(): List<XapiActivity> {
    return buildList {
        objectActivityOrNull()?.also { add(it) }
        context?.contextActivities?.also { ctxActivities ->
            ctxActivities.parent?.also { addAll(it) }
            ctxActivities.grouping?.also { addAll(it) }
            ctxActivities.category?.also { addAll(it) }
            ctxActivities.other?.also { addAll(it) }
        }
    }
}


/**
 * List of all verbs that have any properties defined (e.g. a display name). Exclude those that are
 * id only
 */
fun XapiStatement.allDefinedVerbs(): List<XapiVerb> {
    return buildList {
        verb.display?.also { add(verb) }
        (`object` as? XapiStatement)?.also {
            addAll(it.allDefinedVerbs())
        }
    }
}

fun XapiStatement.allVerbs(): List<XapiVerb> {
    return buildList {
        add(verb)
        (`object` as? XapiStatement)?.also {
            addAll(it.allVerbs())
        }
    }
}

fun XapiStatement.copyWithIdIfNotSet() : XapiStatement {
    val stmtId = id
    return if(stmtId != null) {
        this
    }else {
        copy(id = Uuid.random())
    }
}
