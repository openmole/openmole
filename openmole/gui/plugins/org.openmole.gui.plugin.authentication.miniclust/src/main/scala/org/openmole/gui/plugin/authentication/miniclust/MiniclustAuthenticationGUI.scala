/**
 * Created by Romain Reuillon on 28/11/16.
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU Affero General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 *
 */
package org.openmole.gui.plugin.authentication.miniclust

import com.raquo.laminar.api.L.*
import io.github.nguyenyou.webawesome.laminar.Input
import org.openmole.gui.client.ext.*
import org.openmole.gui.shared.api.*
import org.openmole.gui.shared.data.*
import org.scalajs.dom.HTMLElement

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.scalajs.js
import scala.scalajs.js.annotation.*

object TopLevelExports:
  @JSExportTopLevel("authentication_miniclust")
  val sshlogin = js.Object:
    given MiniclustAuthenticationServerAPI()
    new org.openmole.gui.plugin.authentication.miniclust.MiniclustAuthenticationFactory

class MiniclustAuthenticationFactory(using api: MiniclustAuthenticationAPI) extends AuthenticationPluginFactory:
  type AuthType = MiniclustAuthenticationData

  def buildEmpty = new MiniclustAuthenticationGUI

  def build(data: AuthType) = new MiniclustAuthenticationGUI(data)

  def name = "MiniClust Login/Password"

  def getData(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[AuthType]] = api.loginAuthentications()

  def remove(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = api.removeAuthentication(data)

  def test(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[Test]] = api.testAuthentication(data)

class MiniclustAuthenticationGUI(val data: MiniclustAuthenticationData = MiniclustAuthenticationData())(using api: MiniclustAuthenticationAPI) extends AuthenticationPlugin[MiniclustAuthenticationData]:
  def name = s"${data.login}@${data.url}"

  val login = Var(data.login)
  val password = Var(data.password)
  val url = Var(data.url)

  val loginInput = Input(_.label := "Login", _.value <-- login.signal, _.placeholder := "Login", _.marginTop.px(50), _.onInput.mapToValue --> login)()
  val passwordInput = Input(_.label := "Password", _.value <-- password.signal, _.placeholder := "Password", _.marginTop.px(20), _.`typ` := "password", _.passwordToggle := true, _.onInput.mapToValue --> password)()
  val urlInput = Input(_.label := "Target host", _.value <-- url.signal, _.placeholder := "Host", _.marginTop.px(20), _.onInput.mapToValue --> url)()

  def panel(using api: ServerAPI, basePath: BasePath, notificationAPI: NotificationService): HtmlElement =
    div(
      flexColumn,
      loginInput,
      passwordInput,
      urlInput,
    )

  def save(using basePath: BasePath, notificationAPI: NotificationService) =
    for
      _ <- api.removeAuthentication(data)
      _ <- api.addAuthentication(MiniclustAuthenticationData(login.now(), password.now(), url.now()))
    yield ()

