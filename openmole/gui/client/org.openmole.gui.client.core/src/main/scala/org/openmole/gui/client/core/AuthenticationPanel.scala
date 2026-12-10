package org.openmole.gui.client.core

/*
 * Copyright (C) 17/05/15 // mathieu.leclaire@openmole.org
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

import org.openmole.gui.client.ext.*
import io.github.nguyenyou.webawesome.laminar.*
import io.github.nguyenyou.webawesome.laminar.SharedTypes.ThemeVariant

import scala.concurrent.Future
import scala.concurrent.ExecutionContext.Implicits.global
import org.openmole.gui.shared.data.*
import com.raquo.laminar.api.L.*
import com.raquo.laminar.api.features.unitArrows
import io.github.nguyenyou.webawesome.laminar.CommonKeys.ThemeVariant
import org.openmole.gui.client.core.NotificationManager.toService
import org.openmole.gui.shared.api.*
import org.openmole.gui.client.tool.bootstrapnative.Selector.Options
import org.openmole.gui.client.tool.Tools.*

object AuthenticationPanel:

  case class TestingAuthentication(auth: AuthenticationPlugin[?], tests: Signal[Seq[Test]], factoryName: String, remove: () => Future[Unit])

  case class DisplayedAuthentication(plugin: AuthenticationPlugin[?], factoryName: String)

  val currentAuthentication: Var[Option[DisplayedAuthentication]] = Var(None)
  val testingAuthentications: Var[Seq[TestingAuthentication]] = Var(Seq())

  def render(using panels: Panels, api: ServerAPI, basePath: BasePath, plugins: GUIPlugins) =
    given NotificationService = NotificationManager.toService(panels.notifications)

    def refreshAuthentications =
      val tested =
        for
          factory <- plugins.authenticationFactories
        yield
          factory.getData.map: data =>
            data.map: d =>
              TestingAuthentication(factory.build(d), EventStream.fromFuture(factory.test(d), true).toSignal(Seq()), factory.name, () => factory.remove(d))
          .recover: e =>
            toService(panels.notifications).notify(NotificationLevel.Error, s"Error while getting authentication", org.openmole.gui.client.ext.ClientUtil.errorTextArea(ErrorData.toStackTrace(e)))
            Seq()

      Future.sequence(tested).map(_.flatten).foreach(testingAuthentications.set)

    def getAuthSelector(factoryName: String) =
      val factories =
        plugins.authenticationFactories.sortBy(_.name).map: f =>
          UOption(_.value := f.name)(f.name)

      def getFactory(name: String) =
        plugins.authenticationFactories.filter(_.name == name).headOption

      Select(
        _.styleAttr := "--wa-form-control-activated-color: #bdadc4",
        _.value <-- currentAuthentication.signal.map(_.map(_.factoryName).getOrElse("")),
        _.onInput.mapToValue --> { b =>
          currentAuthentication.set:
            getFactory(b).map: f =>
              DisplayedAuthentication(f.buildEmpty, f.name)
        }
      )(factories *)

    def save =
      currentAuthentication.now().foreach: auth =>
        auth.plugin.save.andThen: _ =>
          currentAuthentication.set(None)
          refreshAuthentications

    val newButton =
      Button(
        _.cls := "purple",
        _.marginLeft.px(40),
        _.onClick --> { _ =>
          currentAuthentication.set:
            plugins.authenticationFactories.sortBy(_.name).headOption.map: factory =>
              DisplayedAuthentication(factory.buildEmpty, factory.name)
        })("New authentication")

    val saveButton =
      Button(
        _.cls := "purple",
        _.onClick --> { _ => save }
      )("Save")

    val cancelButton =
      Button(
        _.variant.neutral,
        _.appearance.outlined,
        _.onClick --> { _ =>
          currentAuthentication.update: as =>
            as match
              case None => panels.closeExpandable
              case _ =>
            None
        }
      )("Cancel")

    case class Reactive(testingAuthentication: TestingAuthentication, i: Int):

      val errorOn = Var(false)
      val currentStack: Var[String] = Var("")

      def toLabel(test: Test) =

        test match
          case t: PassedTest =>
            Badge(
              _.variant.success,
              _.color.white, _.fontWeight.bold, _.fontSize.px(14),
              _.marginLeft.px(30))(t.message)
          case t: FailedTest =>
            Badge(
              _.variant.danger,
              _.color.white, _.fontWeight.bold, _.fontSize.px(14),
              _.marginLeft.px(30),
              _.onClick --> { _ =>
                currentStack.set(t.error.map(ErrorData.stackTrace).getOrElse(""))
                errorOn.update(!_)
              }
            )(t.message)

      def columnizer(el: HtmlElement) = div(el, width.px(150))

      def render =
        div(flexRow,
          cls := "docEntry",
          backgroundColor := (if i % 2 == 0 then "#d1dbe4" else "#f4f4f4"),
          a(
            testingAuthentication.auth.name, float.left, color := "#222", width.px(350), cursor.pointer,
            onClick -->
              currentAuthentication.set:
                Some(DisplayedAuthentication(testingAuthentication.auth, testingAuthentication.factoryName))
          ),
          div(width.px(200), display.flex, justifyContent.start,
            Badge(
              _.variant.neutral, _.appearance.outlined,
              _.backgroundColor := "#3f3d56", _.color.white, _.fontWeight.bold,
              _.fontSize.px(14))(testingAuthentication.factoryName)
          ),
          Icon(
            _.name := "trash",
            _.cursor.pointer,
            _.color := "#3f3d56",
            _.marginLeft.px(15),
            _.onClick --> { _ =>
              testingAuthentication.remove().andThen: _ =>
                refreshAuthentications
            }
          )(),
          div(
            children <--
              testingAuthentication.tests.map: tests =>
                tests.map(t => columnizer(toLabel(t)))
          )
        )


    val authPanel =
      div(marginTop.px(50),
        child <-- currentAuthentication.signal.map:
          case Some(p) =>
            div(
              padding.px(20), width.px(400),
              getAuthSelector(p.factoryName),
              p.plugin.panel.amend(
                div(
                  marginTop.px(20),
                  display.flex,
                  justifyContent.flexEnd,
                  ButtonGroup(_.label := "authSave", _.marginLeft.px(40))(saveButton, cancelButton)
                )
              )
            )
          case None =>
            div(
              children <--
                testingAuthentications.signal.map: as =>
                  as.zipWithIndex.map: (a, i) =>
                    //for (a ← auths()) yield {
                    val r = Reactive(a, i)
                    div(flexColumn,
                      r.render,
                      r.errorOn.signal.expand(
                        textArea(fontSize := "15px",
                          dropdownError,
                          child.text <-- r.currentStack.signal
                        )
                      )
                    )
            )
      )

    div(
      div(margin.px(20), flexRow, alignItems.center,
        div(cls := "close-button bi-x", backgroundColor := "#bdadc4", borderRadius.px(20), onClick --> { _ => panels.closeExpandable }),
        newButton
      ),
      authPanel,
      onMountCallback(_ => refreshAuthentications),
      onUnmountCallback(_ => currentAuthentication.set(None))
    )


