package org.openmole.gui.client.core

import io.github.nguyenyou.webawesome.laminar.*
import com.raquo.laminar.api.L.*
import scala.concurrent.ExecutionContext.Implicits.global
import org.openmole.gui.client.core.files.TreeNodeManager
import org.openmole.gui.client.ext.*
import org.openmole.gui.shared.api.*
import org.openmole.gui.shared.data.*


/*
 * Copyright (C) 10/08/15 // mathieu.leclaire@openmole.org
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
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

class PluginPanel:

  private lazy val plugins: Var[Seq[Plugin]] = Var(Seq())

  def getPlugins(using api: ServerAPI, basePath: BasePath) = api.listPlugins().map { p => plugins.set(p.toSeq) }

  def pluginTable(using api: ServerAPI, basePath: BasePath, panels: Panels) =
    div(
      children <-- plugins.signal.combineWith(panels.expandablePanel.signal).map {
        case (ps, _) =>
          ps.zipWithIndex.map { case (p, i) =>
            div(
              cls := "docEntry",
              backgroundColor := {
                if (i % 2 == 0) "#d1dbe4" else "#f4f4f4"
              },
              div(p.projectSafePath.path.mkString, width.px(550)),
              Badge(
                _.variant.neutral, _.appearance.outlined,
                _.backgroundColor := "#3f3d56", _.color.white, _.fontWeight.bold,
                _.fontSize.px(14))(CoreUtils.longTimeToString(p.time)),
              onClick --> { _ =>
                panels.treeNodePanel.treeNodeManager.switch(p.projectSafePath.parent)
                //panels.treeNodePanel.treeNodeManager.computeCurrentSons
                panels.closeExpandable
              }
            )
          }
      }
    )

  def render(using api: ServerAPI, basePath: BasePath, panels: Panels): HtmlElement =
    div(
      div(margin.px(20), flexRow, alignItems.center,
        div(cls := "close-button bi-x", backgroundColor := "#bdadc4", borderRadius.px(20), onClick --> { _ => panels.closeExpandable }),
      ),
      pluginTable
    )
