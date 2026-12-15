import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-cash-page",
  imports: [CommonModule, FormsModule],
  templateUrl: "./cash-page.html",
})
export class CashPage {
  readonly state = injectPageState();
}
