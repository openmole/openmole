package org.openmole.core.workflow.task

/*
 * Copyright (C) 2024 Romain Reuillon
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

import org.openmole.core.argument.Validate
import org.openmole.core.workflow.task
import org.openmole.core.workflow.*
import org.openmole.core.workflow.dsl.*
import org.openmole.core.setter.*
import org.openmole.core.workflow.validation.*
import monocle.Focus



object TryTask:
  given InfoBuilder[TryTask] = InfoBuilder(Focus[TryTask](_.info))
  given InputOutputBuilder[TryTask] = InputOutputBuilder(Focus[TryTask](_.config))

  def apply(task: Task)(using sourcecode.Name, DefinitionScope) =
    val tt =
      new TryTask(
      task,
      config = task.config,
      info = InfoConfig()
    )

    tt set (
      dsl.inputs ++= task.outputs
    )

case class TryTask(
  task:                   Task,
  config:                 InputOutputConfig,
  info:                   InfoConfig) extends Task with ValidateTask:

  override def validate: Validate = ValidateTask.validate(task)

  override def apply(taskExecutionBuildContext: TaskExecutionBuildContext) =
    val taskProcessing = task(taskExecutionBuildContext)
    TaskExecution: p =>
      import p.*
      try TaskExecution.execute(taskProcessing, executionContext).from(context)
      catch
        case _: Throwable =>
          p.context
