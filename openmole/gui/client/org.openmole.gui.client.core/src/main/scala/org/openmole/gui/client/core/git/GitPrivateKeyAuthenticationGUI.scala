package org.openmole.gui.client.core.git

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

import com.raquo.laminar.api.L.*
import io.github.nguyenyou.webawesome.laminar.*
import org.openmole.gui.client.ext.*
import org.openmole.gui.shared.api.*
import org.openmole.gui.shared.data.*

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future
import scala.scalajs.js
import scala.scalajs.js.annotation.*


class GitPrivateKeyAuthenticationFactory(api: ServerAPI) extends AuthenticationPluginFactory:
  type AuthType = GitPrivateKeyAuthenticationData
  def buildEmpty = new GitPrivateKeyAuthenticationGUI(api, GitPrivateKeyAuthenticationData.empty)
  def build(data: AuthType) = new GitPrivateKeyAuthenticationGUI(api, data)
  def name = "Git SSH Private key"
  def getData(using basePath: BasePath, notificationAPI: NotificationService): Future[Seq[AuthType]] = api.gitAuthentications()
  def test(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = api.testGitAuthentication(data)
  def remove(data: AuthType)(using basePath: BasePath, notificationAPI: NotificationService) = api.removeGitAuthentication(data, true)


class GitPrivateKeyAuthenticationGUI(api: ServerAPI, data: GitPrivateKeyAuthenticationData) extends AuthenticationPlugin[GitPrivateKeyAuthenticationData]:

  val password = Var(data.password)
  val privateKeyUploader = AuthenticationUploaderUI(data.privateKey, data.directory)
  val passwordInput = Input(_.label := "Password", _.value <-- password.signal, _.placeholder := "Password", _.marginTop.px(20), _.`typ` := "password", _.passwordToggle := true, _.onInput.mapToValue --> password)()

  def name = data.privateKeyPath.map(_.name).getOrElse("No Name")

  def panel(using api: ServerAPI, basePath: BasePath, notificationAPI: NotificationService) = div(
    flexColumn,
    privateKeyUploader.view.amend(marginTop.px(50)),
    passwordInput,
  )

  def save(using basePath: BasePath, notificationAPI: NotificationService) =
    api.removeGitAuthentication(data, false).andThen: _ =>
      val data =
        GitPrivateKeyAuthenticationData(
          privateKey = privateKeyUploader.file.now(),
          password = password.now(),
          directory = privateKeyUploader.directory
        )

      api.addGitAuthentication(data)

