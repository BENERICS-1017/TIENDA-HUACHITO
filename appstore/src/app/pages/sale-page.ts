import { Component } from "@angular/core";
import { CommonModule } from "@angular/common";
import { FormsModule } from "@angular/forms";
import { SolesPipe } from "../shared/store-format.pipe";
import { injectPageState } from "./page-state";

@Component({
  selector: "app-sale-page",
  imports: [CommonModule, FormsModule, SolesPipe],
  templateUrl: "./sale-page.html",
})
export class SalePage {
  readonly state = injectPageState();
}
