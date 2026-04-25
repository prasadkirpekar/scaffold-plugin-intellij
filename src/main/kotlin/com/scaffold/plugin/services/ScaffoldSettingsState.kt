package com.scaffold.plugin.services

import com.intellij.openapi.components.PersistentStateComponent
import com.intellij.openapi.components.State
import com.intellij.openapi.components.Storage
import com.intellij.openapi.components.service
import com.intellij.openapi.project.Project
import com.scaffold.plugin.domain.OutputMode

@State(name = "ScaffoldSettings", storages = [Storage("scaffold.settings.xml")])
class ScaffoldSettingsState : PersistentStateComponent<ScaffoldSettingsState.State> {
    data class State(
        var dataFolder: String = ".scaffold",
        var taskPlanTemplate: String = DEFAULT_TASK_PLAN_TEMPLATE,
        var taskPlanOutputMode: String = OutputMode.BOTH.name,
        var codeTemplate: String = DEFAULT_CODE_TEMPLATE,
        var codeOutputMode: String = OutputMode.BOTH.name,
    )

    private var state = State()

    override fun getState(): State = state

    override fun loadState(state: State) {
        this.state = state
    }

    fun outputModeTaskPlan(): OutputMode = parseMode(state.taskPlanOutputMode)

    fun outputModeCode(): OutputMode = parseMode(state.codeOutputMode)

    fun snapshot(): State = state.copy()

    fun update(mutator: (State) -> Unit) {
        val copy = state.copy()
        mutator(copy)
        state = copy
    }

    private fun parseMode(value: String): OutputMode = runCatching { OutputMode.valueOf(value) }.getOrDefault(OutputMode.BOTH)

    companion object {
        const val DEFAULT_TASK_PLAN_TEMPLATE = """
Create a detailed task plan for implementing the requested change.

Use the following context:
- Knowledge Base Index Path: {{knowledgeBaseIndexPath}}
- PRD Index Path: {{prdIndexPath}}
- Design Index Path: {{designIndexPath}}
- Engineering Plan Index Path: {{engineeringPlanIndexPath}}
- Ready To Build Path: {{readyToBuildPath}}
"""

        const val DEFAULT_CODE_TEMPLATE = """
Implement the requested code change based on the planning context.

Context:
- Knowledge Base Index Path: {{knowledgeBaseIndexPath}}
- PRD Index Path: {{prdIndexPath}}
- Design Index Path: {{designIndexPath}}
- Engineering Plan Index Path: {{engineeringPlanIndexPath}}
- Ready To Build Path: {{readyToBuildPath}}
"""

        fun getInstance(project: Project): ScaffoldSettingsState = project.service()
    }
}
